package com.archreview.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;

import com.archreview.user.Role;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WorkflowIT extends IntegrationTest {
    String alex;
    String taylor;
    String jordan;
    String sam;
    String admin;

    @BeforeEach
    void people() {
        alex = tokenFor("alex@example.com", Role.SUBMITTER);
        taylor = tokenFor("taylor@example.com", Role.SUBMITTER);
        jordan = tokenFor("jordan@example.com", Role.REVIEWER);
        sam = tokenFor("sam@example.com", Role.REVIEWER);
        admin = tokenFor("admin@example.com", Role.ADMIN);
    }

    @Test
    void fullReviewFromDraftToApproval() throws Exception {
        long id = createRequest(alex, "Track expenses", "INTERNAL");
        getAs(alex, "/api/requests/" + id)
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.allowedActions", contains("SUBMIT")))
                .andExpect(jsonPath("$.permissions.canEdit").value(true));

        transition(alex, id, "SUBMIT", null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        transition(jordan, id, "START_REVIEW", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewer.email").value("jordan@example.com"))
                .andExpect(jsonPath("$.allowedActions", containsInAnyOrder("REQUEST_CHANGES", "APPROVE", "REJECT")));

        assessAll(jordan, id, "API-02");
        getAs(jordan, "/api/requests/" + id + "/review")
                .andExpect(jsonPath("$.gapCount").value(1))
                .andExpect(jsonPath("$.approvalBlockers", hasSize(0)))
                .andExpect(jsonPath("$.riskLevel").value("LOW"));

        transition(jordan, id, "APPROVE", "Looks good").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.decidedAt").exists())
                .andExpect(jsonPath("$.allowedActions", hasSize(0)))
                .andExpect(jsonPath("$.history[*].action",
                        hasItem("APPROVED")))
                .andExpect(jsonPath("$.history[0].action").value("CREATED"));
    }

    @Test
    void approvalWaitsForEveryItemAndNoCriticalGaps() throws Exception {
        long id = inReview(alex, jordan, "Store files", "INTERNAL");
        record(jordan, id, itemId("SEC-01"), "PASS").andExpect(status().isOk());

        transition(jordan, id, "APPROVE", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.reasons[0]").value("20 checklist items have not been assessed."));

        assessAll(jordan, id, "AUTH-02");
        transition(jordan, id, "APPROVE", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.reasons", hasSize(1)))
                .andExpect(jsonPath("$.reasons[0]", startsWith("Critical gap on AUTH-02")));
        getAs(jordan, "/api/requests/" + id).andExpect(jsonPath("$.riskLevel").value("HIGH"));

        // Fixing the gap unblocks approval.
        record(jordan, id, itemId("AUTH-02"), "PASS").andExpect(status().isOk());
        transition(jordan, id, "APPROVE", null).andExpect(status().isOk());
    }

    @Test
    void changesRequestedNeedsANoteAndGoesBackToTheSubmitter() throws Exception {
        long id = inReview(alex, jordan, "Chat with customers", "INTERNAL");
        transition(jordan, id, "REQUEST_CHANGES", "  ").andExpect(status().isBadRequest());
        transition(jordan, id, "REQUEST_CHANGES", "Add the data flow").andExpect(status().isOk())
                .andExpect(jsonPath("$.decisionNote").value("Add the data flow"));

        getAs(alex, "/api/requests/" + id).andExpect(jsonPath("$.permissions.canEdit").value(true))
                .andExpect(jsonPath("$.allowedActions", contains("SUBMIT")));
        transition(alex, id, "SUBMIT", null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        // Findings from round one are kept for round two.
        transition(jordan, id, "START_REVIEW", null).andExpect(status().isOk());
    }

    @Test
    void submittersCannotReviewAndReviewersCannotReviewTheirOwn() throws Exception {
        long id = createRequest(jordan, "Reviewer's own tool", "INTERNAL");
        transition(jordan, id, "SUBMIT", null).andExpect(status().isOk());
        transition(jordan, id, "START_REVIEW", null).andExpect(status().isForbidden());
        transition(alex, id, "START_REVIEW", null).andExpect(status().isNotFound());

        transition(sam, id, "START_REVIEW", null).andExpect(status().isOk());
        // Jordan can see it (staff) but isn't the assigned reviewer.
        record(jordan, id, itemId("SEC-01"), "PASS").andExpect(status().isForbidden());
        transition(jordan, id, "APPROVE", null).andExpect(status().isForbidden());
    }

    @Test
    void wrongStateIsAConflict() throws Exception {
        long id = createRequest(alex, "Draft only", "INTERNAL");
        transition(jordan, id, "START_REVIEW", null).andExpect(status().isConflict());
        record(jordan, id, itemId("SEC-01"), "PASS").andExpect(status().isConflict());
    }

    @Test
    void sensitiveDataNeedsADocumentBeforeSubmission() throws Exception {
        long id = createRequest(alex, "Handle payroll", "RESTRICTED");
        transition(alex, id, "SUBMIT", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", startsWith("Requests that handle confidential or restricted data")));
        attach(alex, id, "architecture.pdf").andExpect(status().isCreated());
        transition(alex, id, "SUBMIT", null).andExpect(status().isOk());
    }

    @Test
    void submittersOnlySeeTheirOwnRequests() throws Exception {
        long mine = createRequest(alex, "Mine", "INTERNAL");
        long theirs = createRequest(taylor, "Theirs", "INTERNAL");
        getAs(alex, "/api/requests/" + theirs).andExpect(status().isNotFound());
        getAs(alex, "/api/requests").andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(mine));
        getAs(jordan, "/api/requests").andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void editingIsLimitedAndStaleEditsAreRefused() throws Exception {
        long id = createRequest(alex, "Original title", "INTERNAL");
        Map<String, Object> form = requestForm("New title", "CONFIDENTIAL");
        form.put("version", 0);
        send(put("/api/requests/" + id), alex, form).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.history[1].detail").value("Changed title, purpose, data classification, review intake"));

        // Someone editing from the old copy gets a conflict instead of overwriting.
        form.put("title", "Stale edit");
        send(put("/api/requests/" + id), alex, form).andExpect(status().isConflict());

        form.put("version", 1);
        send(put("/api/requests/" + id), taylor, form).andExpect(status().isNotFound());
        send(put("/api/requests/" + id), jordan, form).andExpect(status().isForbidden());
    }

    @Test
    void onlyDraftsCanBeDeleted() throws Exception {
        long id = createRequest(alex, "Throwaway", "INTERNAL");
        long submitted = createRequest(alex, "Keep", "INTERNAL");
        transition(alex, submitted, "SUBMIT", null);
        mvc.perform(delete("/api/requests/" + submitted).header("Authorization", "Bearer " + alex))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/requests/" + id).header("Authorization", "Bearer " + alex))
                .andExpect(status().isNoContent());
        getAs(alex, "/api/requests/" + id).andExpect(status().isNotFound());
    }

    @Test
    void adminsCanReassignButNotToTheSubmitter() throws Exception {
        long id = inReview(alex, jordan, "Reassign me", "INTERNAL");
        long samId = users.findByEmailIgnoreCase("sam@example.com").orElseThrow().getId();
        long alexId = users.findByEmailIgnoreCase("alex@example.com").orElseThrow().getId();

        send(post("/api/requests/" + id + "/assign"), jordan, Map.of("reviewerId", samId)).andExpect(status().isForbidden());
        send(post("/api/requests/" + id + "/assign"), admin, Map.of("reviewerId", alexId)).andExpect(status().isBadRequest());
        send(post("/api/requests/" + id + "/assign"), admin, Map.of("reviewerId", samId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewer.email").value("sam@example.com"));
        record(sam, id, itemId("SEC-01"), "PASS").andExpect(status().isOk());
        record(jordan, id, itemId("SEC-01"), "PASS").andExpect(status().isForbidden());
    }

    @Test
    void commentsAreSharedAndAudited() throws Exception {
        long id = inReview(alex, jordan, "Discuss", "INTERNAL");
        send(post("/api/requests/" + id + "/comments"), jordan, Map.of("body", "Which region is the data in?"))
                .andExpect(status().isCreated());
        send(post("/api/requests/" + id + "/comments"), alex, Map.of("body", "US East"))
                .andExpect(status().isCreated());
        send(post("/api/requests/" + id + "/comments"), taylor, Map.of("body", "Not mine")).andExpect(status().isNotFound());
        getAs(alex, "/api/requests/" + id)
                .andExpect(jsonPath("$.comments[*].body", contains("Which region is the data in?", "US East")))
                .andExpect(jsonPath("$.history[-1].action").value("COMMENTED"));
    }

    private long inReview(String submitter, String reviewer, String title, String classification) throws Exception {
        long id = createRequest(submitter, title, classification);
        transition(submitter, id, "SUBMIT", null).andExpect(status().isOk());
        transition(reviewer, id, "START_REVIEW", null).andExpect(status().isOk());
        return id;
    }
}

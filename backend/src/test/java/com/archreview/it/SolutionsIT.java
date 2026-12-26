package com.archreview.it;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.archreview.user.Role;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SolutionsIT extends IntegrationTest {
    String alex;
    String taylor;
    String jordan;
    long approved;
    long pending;
    long aiApproved;

    @BeforeEach
    void data() throws Exception {
        alex = tokenFor("alex@example.com", Role.SUBMITTER);
        taylor = tokenFor("taylor@example.com", Role.SUBMITTER);
        jordan = tokenFor("jordan@example.com", Role.REVIEWER);

        approved = approve(alex, createRequest(alex, "Team wiki", "INTERNAL"), "Approved for internal runbooks only.");

        Map<String, Object> form = requestForm("Support assistant", "CONFIDENTIAL");
        @SuppressWarnings("unchecked")
        Map<String, Object> intake = (Map<String, Object>) form.get("intake");
        intake.put("usesAi", true);
        intake.put("productType", "VENDOR_CUSTOMIZED");
        intake.put("ai", Map.of("model", "Vendor-hosted LLM", "modelTypes", List.of("VENDOR_HOSTED_LLM"),
                "dataUse", "PROCESSING_ONLY", "sensitiveDataShared", false));
        String body = send(post("/api/requests"), alex, form).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long ai = ((Number) JsonPath.read(body, "$.id")).longValue();
        attach(alex, ai, "assistant-architecture.pdf").andExpect(status().isCreated());
        aiApproved = approve(alex, ai, null);

        pending = createRequest(alex, "Secret project", "INTERNAL");
        transition(alex, pending, "SUBMIT", null).andExpect(status().isOk());
    }

    private long approve(String submitter, long id, String note) throws Exception {
        transition(submitter, id, "SUBMIT", null).andExpect(status().isOk());
        transition(jordan, id, "START_REVIEW", null).andExpect(status().isOk());
        assessAll(jordan, id);
        transition(jordan, id, "APPROVE", note).andExpect(status().isOk());
        return id;
    }

    @Test
    void everyoneSeesApprovedSolutionsButNotOtherPeoplesRequests() throws Exception {
        getAs(taylor, "/api/solutions")
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", contains("Support assistant", "Team wiki")));

        // Taylor still can't open or list Alex's requests, approved or not.
        getAs(taylor, "/api/requests").andExpect(jsonPath("$.totalItems").value(0));
        getAs(taylor, "/api/requests/" + approved).andExpect(status().isNotFound());
        getAs(taylor, "/api/requests/" + pending).andExpect(status().isNotFound());
    }

    @Test
    void pendingRequestsAreNotInTheCatalog() throws Exception {
        getAs(taylor, "/api/solutions/" + pending).andExpect(status().isNotFound());
        getAs(alex, "/api/solutions/" + pending).andExpect(status().isNotFound());
    }

    @Test
    void theCatalogShowsTheSolutionButNotTheReviewInternals() throws Exception {
        getAs(taylor, "/api/solutions/" + approved).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.title").value("Team wiki"))
                .andExpect(jsonPath("$.summary.productType").value("SAAS_SUBSCRIPTION"))
                .andExpect(jsonPath("$.requirementsFit").exists())
                .andExpect(jsonPath("$.approvalNote").value("Approved for internal runbooks only."))
                .andExpect(jsonPath("$.approvedBy").value("jordan"))
                .andExpect(jsonPath("$.connections").doesNotExist())
                .andExpect(jsonPath("$.storage").doesNotExist())
                .andExpect(jsonPath("$.comments").doesNotExist())
                .andExpect(jsonPath("$.attachments").doesNotExist())
                .andExpect(jsonPath("$.history").doesNotExist());
        getAs(taylor, "/api/solutions/" + aiApproved)
                .andExpect(jsonPath("$.ai.model").value("Vendor-hosted LLM"))
                .andExpect(jsonPath("$.ai.dataUse").value("PROCESSING_ONLY"));
    }

    @Test
    void theCatalogCanBeSearchedAndFiltered() throws Exception {
        getAs(taylor, "/api/solutions?q=wiki").andExpect(jsonPath("$[*].title", contains("Team wiki")));
        getAs(taylor, "/api/solutions?usesAi=true").andExpect(jsonPath("$[*].title", contains("Support assistant")));
        getAs(taylor, "/api/solutions?productType=VENDOR_CUSTOMIZED").andExpect(jsonPath("$", hasSize(1)));
        getAs(taylor, "/api/solutions?data=CONFIDENTIAL&data=RESTRICTED").andExpect(jsonPath("$[*].title", contains("Support assistant")));
        getAs(taylor, "/api/solutions?productType=OPEN_SOURCE").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void signingInIsRequired() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/solutions"))
                .andExpect(status().isUnauthorized());
    }
}

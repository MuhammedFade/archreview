package com.archreview.it;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.archreview.user.Role;
import com.jayway.jsonpath.JsonPath;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChecklistAndAttachmentIT extends IntegrationTest {

    private Map<String, Object> item(String code, boolean critical) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("category", "SECURITY");
        m.put("question", "Is " + code + " covered?");
        m.put("weight", 3);
        m.put("critical", critical);
        m.put("sortOrder", 999);
        return m;
    }

    @Test
    void theDefaultChecklistCoversEveryCategory() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        getAs(alex, "/api/checklist").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(21))
                .andExpect(jsonPath("$[*].category", hasItem("NETWORK")))
                .andExpect(jsonPath("$[?(@.critical == true)].code",
                        org.hamcrest.Matchers.containsInAnyOrder("AUTH-01", "AUTH-02", "DATA-01")));
    }

    @Test
    void onlyAdminsChangeTheChecklist() throws Exception {
        String jordan = tokenFor("jordan@example.com", Role.REVIEWER);
        String admin = tokenFor("admin@example.com", Role.ADMIN);
        send(post("/api/checklist"), jordan, item("TST-01", false)).andExpect(status().isForbidden());

        String body = send(post("/api/checklist"), admin, item("TST-01", true)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(body, "$.id");
        send(post("/api/checklist"), admin, item("TST-01", false)).andExpect(status().isConflict());

        Map<String, Object> bad = item("lowercase", false);
        bad.put("weight", 9);
        send(post("/api/checklist"), admin, bad).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.code").exists())
                .andExpect(jsonPath("$.fields.weight").exists());

        Map<String, Object> retire = item("TST-01", true);
        retire.put("active", false);
        send(put("/api/checklist/" + id), admin, retire).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        getAs(jordan, "/api/checklist").andExpect(jsonPath("$[*].code", not(hasItem("TST-01"))));
        getAs(admin, "/api/checklist?includeInactive=true").andExpect(jsonPath("$[*].code", hasItem("TST-01")));
    }

    @Test
    void newChecklistItemsJoinOpenReviews() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        String jordan = tokenFor("jordan@example.com", Role.REVIEWER);
        String admin = tokenFor("admin@example.com", Role.ADMIN);
        long id = createRequest(alex, "Growing checklist", "INTERNAL");
        transition(alex, id, "SUBMIT", null);
        transition(jordan, id, "START_REVIEW", null);
        assessAll(jordan, id);

        send(post("/api/checklist"), admin, item("TST-02", false)).andExpect(status().isCreated());
        getAs(jordan, "/api/requests/" + id + "/review")
                .andExpect(jsonPath("$.totalCount").value(22))
                .andExpect(jsonPath("$.approvalBlockers[0]").value("1 checklist item has not been assessed."));
    }

    @Test
    void uploadListDownloadAndRemoveAttachments() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        String taylor = tokenFor("taylor@example.com", Role.SUBMITTER);
        long id = createRequest(alex, "With files", "INTERNAL");

        String body = attach(alex, id, "Network Diagram.PNG").andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andReturn().getResponse().getContentAsString();
        int fileId = JsonPath.read(body, "$.id");
        attach(alex, id, "evil.html").andExpect(status().isBadRequest());
        attach(taylor, id, "sneaky.pdf").andExpect(status().isNotFound());

        getAs(alex, "/api/requests/" + id).andExpect(jsonPath("$.attachments[0].filename").value("Network Diagram.PNG"));
        mvc.perform(get("/api/requests/" + id + "/attachments/" + fileId).header("Authorization", "Bearer " + alex))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(sampleBytes("Network Diagram.PNG")));
        mvc.perform(get("/api/requests/" + id + "/attachments/" + fileId).header("Authorization", "Bearer " + taylor))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/requests/" + id + "/attachments/" + fileId).header("Authorization", "Bearer " + alex))
                .andExpect(status().isNoContent());
        getAs(alex, "/api/requests/" + id).andExpect(jsonPath("$.attachments.length()").value(0))
                .andExpect(jsonPath("$.history[*].action", hasItem("ATTACHMENT_REMOVED")));
    }

    @Test
    void submittersCannotAddFilesOnceSubmitted() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        String jordan = tokenFor("jordan@example.com", Role.REVIEWER);
        long id = createRequest(alex, "Locked", "INTERNAL");
        transition(alex, id, "SUBMIT", null);
        attach(alex, id, "late.pdf").andExpect(status().isForbidden());
        attach(jordan, id, "reviewer-notes.pdf").andExpect(status().isCreated());
    }
}

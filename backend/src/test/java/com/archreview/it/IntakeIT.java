package com.archreview.it;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.archreview.user.Role;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IntakeIT extends IntegrationTest {
    String alex;
    String jordan;

    @BeforeEach
    void people() {
        alex = tokenFor("alex@example.com", Role.SUBMITTER);
        jordan = tokenFor("jordan@example.com", Role.REVIEWER);
    }

    @Test
    void intakeIsStoredAndShownToReviewers() throws Exception {
        long id = createRequest(alex, "Track expenses", "INTERNAL");
        transition(alex, id, "SUBMIT", null).andExpect(status().isOk());
        getAs(jordan, "/api/requests/" + id)
                .andExpect(jsonPath("$.intake.applicationType").value("SAAS_PLATFORM"))
                .andExpect(jsonPath("$.intake.userTypes", containsInAnyOrder("INTERNAL")))
                .andExpect(jsonPath("$.intake.connections[0].port").value("443"))
                .andExpect(jsonPath("$.intake.storage.encryptionLevels", containsInAnyOrder("DATABASE_TDE")))
                .andExpect(jsonPath("$.intake.transit.minimumTls").value("TLS_1_2"))
                .andExpect(jsonPath("$.intakeMissing", hasSize(0)));
    }

    @Test
    void draftsCanBeSavedHalfDoneButNotSubmitted() throws Exception {
        Map<String, Object> form = requestForm("Half done", "INTERNAL");
        form.put("intake", Map.of("requirements", "Needs SSO", "dataTypes", List.of("INTERNAL"), "usesAi", true));
        String body = send(post("/api/requests"), alex, form).andExpect(status().isCreated())
                .andExpect(jsonPath("$.intakeMissing", hasItem(startsWith("Requirements: explain how"))))
                .andExpect(jsonPath("$.intakeMissing", hasItem("AI: name the model or AI service.")))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        transition(alex, id, "SUBMIT", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Finish the review intake before submitting."))
                .andExpect(jsonPath("$.reasons", hasItem("Encryption: say whether the solution stores data.")));
    }

    @Test
    void dataTypesDecideTheClassification() throws Exception {
        Map<String, Object> form = requestForm("Patient portal", "INTERNAL");
        @SuppressWarnings("unchecked")
        Map<String, Object> intake = (Map<String, Object>) form.get("intake");
        intake.put("dataTypes", List.of("INTERNAL", "HEALTH"));
        form.remove("dataClassification");
        send(post("/api/requests"), alex, form).andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataClassification").value("RESTRICTED"));
    }

    @Test
    void aiAnswersAreRequiredWhenTheSolutionUsesAi() throws Exception {
        Map<String, Object> form = requestForm("Support chatbot", "INTERNAL");
        @SuppressWarnings("unchecked")
        Map<String, Object> intake = (Map<String, Object>) form.get("intake");
        intake.put("usesAi", true);
        intake.put("ai", Map.of("model", "Open-weight model on our own GPUs", "modelTypes", List.of("SELF_HOSTED_OPEN_MODEL"),
                "dataUse", "TRAINING_OR_FINE_TUNING", "sensitiveDataShared", true));
        String body = send(post("/api/requests"), alex, form).andExpect(status().isCreated())
                .andExpect(jsonPath("$.intakeMissing", hasSize(1)))
                .andExpect(jsonPath("$.intakeMissing[0]").value("AI: describe the sensitive data shared with the model."))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        transition(alex, id, "SUBMIT", null).andExpect(status().isConflict());
    }

    @Test
    void requestsFromBeforeTheIntakeStayReadable() throws Exception {
        long id = createRequest(alex, "Old request", "INTERNAL");
        jdbc.update("update review_request set intake = null, status = 'SUBMITTED' where id = ?", id);
        getAs(jordan, "/api/requests/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.intake").doesNotExist())
                .andExpect(jsonPath("$.title").value("Old request"));
    }

    @Test
    void aClassificationIsNeededSomewhere() throws Exception {
        Map<String, Object> form = requestForm("No data type", "INTERNAL");
        form.remove("dataClassification");
        form.remove("intake");
        send(post("/api/requests"), alex, form).andExpect(status().isBadRequest());
        form.put("dataClassification", "PUBLIC");
        form.put("version", 0);
        send(post("/api/requests"), alex, form).andExpect(status().isCreated());
    }

    @Test
    void oversizedIntakeFieldsAreRejected() throws Exception {
        Map<String, Object> form = requestForm("Too long", "INTERNAL");
        @SuppressWarnings("unchecked")
        Map<String, Object> intake = (Map<String, Object>) form.get("intake");
        intake.put("requirements", "x".repeat(5001));
        send(post("/api/requests"), alex, form).andExpect(status().isBadRequest());
        long id = createRequest(alex, "Fine", "INTERNAL");
        form = requestForm("Fine", "INTERNAL");
        form.put("version", 0);
        form.put("intake", Map.of("transit", Map.of("minimumTls", "TLS_9")));
        send(put("/api/requests/" + id), alex, form).andExpect(status().isBadRequest());
    }
}

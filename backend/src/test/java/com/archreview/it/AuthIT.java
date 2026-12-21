package com.archreview.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.archreview.user.Role;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuthIT extends IntegrationTest {

    @Test
    void registerThenLoginThenCallAnEndpoint() throws Exception {
        send(post("/api/auth/register"), null,
                Map.of("email", "New.User@Example.com", "displayName", "New User", "password", "longenough1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("SUBMITTER"))
                .andExpect(jsonPath("$.user.email").value("new.user@example.com"));

        String body = send(post("/api/auth/login"), null, Map.of("email", "new.user@example.com", "password", "longenough1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.token");

        getAs(token, "/api/auth/me").andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("New User"));
    }

    @Test
    void duplicateEmailIsRefused() throws Exception {
        var form = Map.of("email", "dup@example.com", "displayName", "Dup", "password", "longenough1");
        send(post("/api/auth/register"), null, form).andExpect(status().isCreated());
        send(post("/api/auth/register"), null, form).andExpect(status().isConflict());
    }

    @Test
    void wrongPasswordIs401AndShortPasswordIs400() throws Exception {
        tokenFor("someone@example.com", Role.SUBMITTER);
        send(post("/api/auth/login"), null, Map.of("email", "someone@example.com", "password", "nope"))
                .andExpect(status().isUnauthorized());
        send(post("/api/auth/register"), null, Map.of("email", "x@example.com", "displayName", "X", "password", "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void apiNeedsAValidToken() throws Exception {
        mvc.perform(get("/api/requests")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/requests").header("Authorization", "Bearer not-a-jwt")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void onlyAdminsManageUsersAndRoleChangesApplyImmediately() throws Exception {
        String admin = tokenFor("admin@example.com", Role.ADMIN);
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        long alexId = users.findByEmailIgnoreCase("alex@example.com").orElseThrow().getId();

        getAs(alex, "/api/users").andExpect(status().isForbidden());
        getAs(admin, "/api/users").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));

        send(put("/api/users/" + alexId + "/role"), admin, Map.of("role", "REVIEWER"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("REVIEWER"));
        // Alex's old token still says SUBMITTER, but services read the role from the database.
        long id = createRequest(admin, "Admin tool", "INTERNAL");
        transition(admin, id, "SUBMIT", null).andExpect(status().isOk());
        transition(alex, id, "START_REVIEW", null).andExpect(status().isOk());
    }
}

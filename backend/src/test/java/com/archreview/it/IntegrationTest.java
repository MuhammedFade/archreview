package com.archreview.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.archreview.auth.TokenService;
import com.archreview.user.AppUser;
import com.archreview.user.Role;
import com.archreview.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base for tests that run the whole app against a real PostgreSQL in Docker.
 * One container and one Spring context are shared by every integration test class.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JsonMapper json;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected UserRepository users;
    @Autowired protected TokenService tokens;
    @Autowired protected PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("truncate audit_event, request_comment, attachment, finding, review_request, app_user restart identity cascade");
        jdbc.update("delete from checklist_item where code like 'TST-%'");
        jdbc.update("update checklist_item set active = true");
    }

    /** Creates a user directly and returns a bearer token for them. */
    protected String tokenFor(String email, Role role) {
        AppUser u = users.save(new AppUser(email, email.substring(0, email.indexOf('@')),
                passwordEncoder.encode("Password123!"), role));
        return tokens.issue(u);
    }

    protected Map<String, Object> requestForm(String title, String classification) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("vendor", "Acme Software");
        m.put("purpose", "Teams want to " + title.toLowerCase() + ".");
        m.put("dataClassification", classification);
        m.put("hostingModel", "SAAS");
        m.put("authModel", "SSO_OIDC");
        m.put("integrations", "Identity provider");
        m.put("expectedUsers", 100);
        m.put("intake", completeIntake(classification));
        return m;
    }

    /** A review intake with every question answered, handling data of the given classification. */
    protected Map<String, Object> completeIntake(String classification) {
        Map<String, Object> i = new LinkedHashMap<>();
        i.put("requirements", "Single sign-on, audit logging and a 99.9% uptime commitment.");
        i.put("requirementsFit", "The vendor supports OIDC, exports audit logs and publishes a 99.95% SLA.");
        i.put("assumptions", "The identity provider is already in place.");
        i.put("applicationType", "SAAS_PLATFORM");
        i.put("hostingLocation", "Vendor's AWS tenancy, us-east-1");
        i.put("maintainedBy", "VENDOR");
        i.put("technicalSummary", "Multi-tenant SaaS reached over HTTPS with OIDC sign-in.");
        i.put("userTypes", List.of("INTERNAL"));
        i.put("accessMethods", List.of("WEB_BROWSER"));
        i.put("dataTypes", List.of(classification));
        i.put("productType", "SAAS_SUBSCRIPTION");
        i.put("usesAi", false);
        i.put("dataFlowSummary", "Users sign in through the identity provider and work in the browser.");
        i.put("connections", List.of(Map.of("source", "Identity provider", "destination", "Vendor app",
                "protocol", "OIDC / HTTPS", "port", "443", "data", "Sign-in tokens")));
        i.put("storesData", true);
        i.put("storage", Map.of("storageTypes", List.of("STRUCTURED_DATABASE"),
                "encryptionLevels", List.of("DATABASE_TDE"), "algorithm", "AES-256", "keyManagement", "PROVIDER_MANAGED"));
        i.put("transit", Map.of("minimumTls", "TLS_1_2", "mutualTls", false));
        return i;
    }

    protected long createRequest(String token, String title, String classification) throws Exception {
        String body = send(post("/api/requests"), token, requestForm(title, classification))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected ResultActions transition(String token, long id, String action, String note) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", action);
        body.put("note", note);
        return send(post("/api/requests/" + id + "/transitions"), token, body);
    }

    protected ResultActions record(String token, long requestId, long itemId, String result) throws Exception {
        return send(put("/api/requests/" + requestId + "/review/findings/" + itemId), token,
                Map.of("result", result, "comment", "checked"));
    }

    protected ResultActions attach(String token, long requestId, String filename) throws Exception {
        return mvc.perform(multipart("/api/requests/" + requestId + "/attachments")
                .file(new MockMultipartFile("file", filename, "application/octet-stream", sampleBytes(filename)))
                .header("Authorization", "Bearer " + token));
    }

    /** File content whose first bytes match the extension, as a real PDF, PNG or JPG would. */
    protected static byte[] sampleBytes(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) {
            return new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0};
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
        }
        return "%PDF-1.4 diagram".getBytes();
    }

    /** Ids of the active checklist items, with the critical ones flagged. */
    protected List<Map<String, Object>> activeItems() {
        return jdbc.queryForList("select id, code, critical from checklist_item where active order by sort_order, id");
    }

    /** Marks every active item PASS, except the given codes which are marked GAP. */
    protected void assessAll(String token, long requestId, String... gapCodes) throws Exception {
        List<String> gaps = List.of(gapCodes);
        for (Map<String, Object> item : activeItems()) {
            String result = gaps.contains((String) item.get("code")) ? "GAP" : "PASS";
            record(token, requestId, ((Number) item.get("id")).longValue(), result).andExpect(status().isOk());
        }
    }

    protected ResultActions getAs(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    protected ResultActions send(MockHttpServletRequestBuilder req, String token, Object body) throws Exception {
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    protected long itemId(String code) {
        return jdbc.queryForObject("select id from checklist_item where code = ?", Long.class, code);
    }
}

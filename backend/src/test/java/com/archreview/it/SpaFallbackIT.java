package com.archreview.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** The test classpath has a static/index.html, like the single-container Render image. */
class SpaFallbackIT extends IntegrationTest {

    @Test
    void clientSideRoutesGetTheAppShellWithoutSigningIn() throws Exception {
        mvc.perform(get("/requests/12")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/requests/12/edit")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void filesAreNotReplacedByTheAppShell() throws Exception {
        mvc.perform(get("/assets/missing-abc123.js")).andExpect(status().isNotFound());
    }

    @Test
    void apiPathsStayProtected() throws Exception {
        mvc.perform(get("/api/requests")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/does-not-exist")).andExpect(status().isUnauthorized());
    }
}

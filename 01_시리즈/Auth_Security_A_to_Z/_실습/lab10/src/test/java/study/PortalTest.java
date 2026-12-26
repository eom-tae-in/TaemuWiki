package study;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.*;

class PortalTest extends SecurityFixture {
    @Test
    void loginRotatesSessionAndOpensPortal() throws Exception {
        mvc.perform(get("/portal").session(login())).andExpect(status().isOk())
                .andExpect(content().string("signed-in"));
    }

    @Test
    void sessionIsNotAnApiAccessToken() throws Exception {
        mvc.perform(get(A1).session(login())).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionPostNeedsCsrf() throws Exception {
        var s = login();
        mvc.perform(post("/portal/notice").session(s)).andExpect(status().isForbidden());
        mvc.perform(post("/portal/notice").session(s).param("_csrf",csrfValue(s)))
                .andExpect(status().isOk());
    }

    @Test
    void logoutPostWithoutCsrfKeepsSession() throws Exception {
        var s = login();
        mvc.perform(post("/logout").session(s)).andExpect(status().isForbidden());
        mvc.perform(get("/portal").session(s)).andExpect(status().isOk());
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        var s = login();
        mvc.perform(post("/logout").session(s).param("_csrf",csrfValue(s)))
                .andExpect(status().is3xxRedirection());
        assertTrue(s.isInvalid());
    }

    @Test
    void allowedPreflightIsNotAuthorization() throws Exception {
        mvc.perform(options(A1).header("Origin", WEB)
                .header("Access-Control-Request-Method","GET")
                .header("Access-Control-Request-Headers","authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", WEB));
        mvc.perform(get(A1).header("Origin",WEB)).andExpect(status().isUnauthorized());
    }

    @Test
    void otherOriginIsNotInCorsPolicy() throws Exception {
        mvc.perform(options(A1).header("Origin","https://other.example.test")
                .header("Access-Control-Request-Method","GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}

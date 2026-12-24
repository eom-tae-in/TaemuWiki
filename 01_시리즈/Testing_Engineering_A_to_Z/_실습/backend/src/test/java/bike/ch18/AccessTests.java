package bike.ch18;

import bike.*;
import bike.approval.*;
import bike.security.SecurityConfig;
import bike.web.ApprovalController;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 같은 요청을 보안 설정이 다른 네 환경에 보내요. */
class AccessTests {
    static abstract class Base {
        @Autowired MockMvcTester mvc;
        @MockitoBean ApprovalDesk desk;
        @BeforeEach void answer() { when(desk.approve(any())).thenReturn(new Approval("R1", new ApproveCommand("A", "U1", "k1", "B17"), 8)); }

        MvcTestResult ask(String tenant, String token) { return Ask.approval(mvc, tenant, token); }
        void allowed(MvcTestResult result) { assertThat(result).hasStatus(201); }
        void forbidden(MvcTestResult result) { assertThat(result).hasStatus(403); }
    }

    // #region real
    @Nested @WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
    class 진짜_필터 extends Base {
        @Test void 토큰이_없으면_401() { refused("A", null, 401, "LOGIN_REQUIRED"); }
        @Test void 모르는_토큰은_401() { refused("A", "test-X", 401, "LOGIN_REQUIRED"); }
        @Test void 다른_지역이면_403() { refused("B", "test-U1", 403, "WRONG_TENANT"); }
        @Test void 자기_지역이면_201() { allowed(ask("A", "test-U1")); }

        void refused(String tenant, String token, int status, String code) {
            assertThat(ask(tenant, token))
                    .hasStatus(status).bodyJson().isStrictlyEqualTo(Json.code(code));
            verify(desk, never()).approve(any());               // 서비스까지 가지 않아요
        }
    }
    // #endregion

    // #region off
    @Nested @WebMvcTest(ApprovalController.class)
    @AutoConfigureMockMvc(addFilters = false)
    class 필터를_끔 extends Base {
        @Test void 다른_지역이면_403() {
            assertThat(mvc.post().uri("/tenants/B/approvals").principal(() -> "U1")
                    .header("Idempotency-Key", "k1").contentType("application/json")
                    .content(Json.B17)).hasStatus(403);
        }
    }
    // #endregion

    // #region noimport
    @Nested @WebMvcTest(ApprovalController.class)               // SecurityConfig를 빠뜨렸어요
    @WithMockUser(username = "U1", authorities = "TENANT_A")
    class 설정을_안_가져옴 extends Base {
        @Test void 자기_지역이면_201() { allowed(ask("A", "test-U1")); }
        @Test void 다른_지역이면_403() { forbidden(ask("B", "test-U1")); }
    }
    // #endregion

    // #region mockuser
    @Nested @WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
    @WithMockUser(username = "U1", authorities = "TENANT_A")     // 이미 로그인한 셈 쳐요
    class 로그인한_셈_침 extends Base {
        @Test void 다른_지역이면_403() { forbidden(ask("B", null)); }
        @Test void 토큰이_없는데_201() { allowed(ask("A", null)); }
    }
    // #endregion

    // #region weak
    @TestConfiguration static class LoginOnly {
        @Bean SecurityFilterChain api(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(r -> r.anyRequest().authenticated())   // 지역을 안 봐요
                    .csrf(c -> c.disable()).build();
        }
    }
    @Nested @WebMvcTest(ApprovalController.class) @Import(LoginOnly.class)
    @WithMockUser(username = "U1", authorities = "TENANT_A")
    class 지역_규칙을_뺀_결함 extends Base {
        @Test void 자기_지역이면_201() { allowed(ask("A", null)); }
        @Test void 다른_지역이면_403() { forbidden(ask("B", null)); }
    }
    // #endregion
}

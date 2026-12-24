package bike.ch19;

import bike.*;
import bike.approval.*;
import bike.security.OldSecurity;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** 같은 요청 셋을 MockMvc와 실제 포트로 보내요. */
class TwoWaysTests {
    // #region same
    static abstract class SameRequests {
        @Autowired RestTestClient client;                       // 두 환경이 같은 클라이언트를 써요
        @MockitoBean ApprovalDesk desk;

        @Test void 다른_지역이면_403() { assertEquals(403, send("B", "k1")); }

        @Test void 긴_키는_400() { assertEquals(400, send("A", "k".repeat(10_000))); }

        @Test void 예상_못한_예외는_500() {
            when(desk.approve(any())).thenThrow(new IllegalStateException("DB 끊김"));
            assertEquals(500, send("A", "k1"));
        }
    // #endregion

        int send(String tenant, String key) {
            var result = Ask.approval(client, tenant, key).expectBody(String.class).returnResult();
            String body = String.valueOf(result.getResponseBody()).replaceAll("\"timestamp\":\"[^\"]*\"", "\"timestamp\":…").replaceAll("\\s+", " ");
            System.out.println("  받은 것: " + result.getStatus().value() + " " + body.substring(0, Math.min(88, body.length())));
            return result.getStatus().value();
        }
    }

    // #region two
    @Nested @SpringBootTest @AutoConfigureMockMvc @AutoConfigureRestTestClient
    @Import(MySqlConfig.class)
    class 가짜_서블릿 extends SameRequests {}

    @Nested @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
    @AutoConfigureRestTestClient @Import(MySqlConfig.class)
    class 실제_포트 extends SameRequests {}
    // #endregion

    // #region old
    /** 오류 화면을 허용하는 줄이 없던 옛 보안 설정. */
    @Nested @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @AutoConfigureRestTestClient
    @Import({MySqlConfig.class, OldSecurity.class})
    class 실제_포트_옛_설정 extends SameRequests {}

    @Nested @SpringBootTest @AutoConfigureMockMvc @AutoConfigureRestTestClient
    @Import({MySqlConfig.class, OldSecurity.class})
    class 가짜_서블릿_옛_설정 extends SameRequests {}
    // #endregion
}

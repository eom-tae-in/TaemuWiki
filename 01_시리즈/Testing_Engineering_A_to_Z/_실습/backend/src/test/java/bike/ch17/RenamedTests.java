package bike.ch17;

import bike.Ask;
import bike.approval.*;
import bike.security.SecurityConfig;
import bike.web.ApprovalController;
import bike.web.ApprovalController.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.*;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** 필드 이름 규칙을 통째로 바꾼 결함: -Dspring.jackson.property-naming-strategy=SNAKE_CASE */
@WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
class RenamedTests {
    @Autowired MockMvcTester mvc;
    @Autowired ObjectMapper json;
    @MockitoBean ApprovalDesk desk;
    @BeforeEach void approved() { when(desk.approve(any())).thenReturn(new Approval("R1", new ApproveCommand("A", "U1", "k1", "B17"), 8)); }

    // #region weak
    @Test void 상태만_본다() {
        assertThat(post(productRequest())).hasStatus(201);
    }
    @Test void 제품_클래스로_읽어_비교한다() throws Exception {
        String text = post(productRequest()).getResponse().getContentAsString();

        Response body = json.readValue(text, Response.class);          // 서버의 클래스로 다시 읽어요
        assertThat(body).isEqualTo(new Response("R1", "B17", 8, "HELD"));
    }
    String productRequest() { return json.writeValueAsString(new Request("B17")); }
    // #endregion

    // #region strong
    @Test void 글자_그대로_보내고_비교한다() {
        assertThat(post("{\"bikeId\":\"B17\"}"))
                .hasStatus(201).bodyJson().isStrictlyEqualTo("""
                {"approvalId":"R1","bikeId":"B17","heldVersion":8,"state":"HELD"}""");
    }
    // #endregion

    MvcTestResult post(String body) { return Ask.approval(mvc, "A", "test-U1", "k1", "application/json", body); }
}

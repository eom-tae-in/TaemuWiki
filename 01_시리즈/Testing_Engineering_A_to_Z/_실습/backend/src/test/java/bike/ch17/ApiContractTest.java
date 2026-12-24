package bike.ch17;

import bike.*;
import bike.approval.*;
import bike.security.SecurityConfig;
import bike.web.ApprovalController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// #region head
@WebMvcTest(ApprovalController.class)      // 컨트롤러와 MVC만 켜요
@Import(SecurityConfig.class)              // 보안 설정은 직접 넣어야 해요
class ApiContractTest {
    @Autowired MockMvcTester mvc;
    @MockitoBean ApprovalDesk desk;        // 서비스는 대역으로 바꿔요
// #endregion

    // #region ok
    @Test void 올바른_요청은_약속한_본문과_201을_준다() {
        when(desk.approve(any())).thenReturn(approved());

        assertThat(post("k1", "application/json", "{\"bikeId\":\"B17\"}"))
                .hasStatus(201).bodyJson().isStrictlyEqualTo("""
                {"approvalId":"R1","bikeId":"B17","heldVersion":8,"state":"HELD"}""");

        var sent = ArgumentCaptor.forClass(ApproveCommand.class);
        verify(desk).approve(sent.capture());                       // 서비스에 넘어간 값도 봐요
        var expected = new ApproveCommand("A", "U1", "k1", "B17");  // 지역, 사용자, 키, 자전거
        assertThat(sent.getValue()).isEqualTo(expected);
    }
    // #endregion

    // #region bad
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            번호가 없음 | k1 | json | {}                 | 400 | INVALID_INPUT
            번호가 빈칸 | k1 | json | {"bikeId":" "}     | 400 | INVALID_INPUT
            이름이 다름 | k1 | json | {"bike_id":"B17"}  | 400 | INVALID_INPUT
            목록을 넣음 | k1 | json | {"bikeId":["B17"]} | 400 | UNREADABLE_BODY
            JSON이 끊김 | k1 | json | {"bikeId":         | 400 | UNREADABLE_BODY
            JSON이 아님 | k1 | xml  | {"bikeId":"B17"}   | 415 | JSON_ONLY
            키가 없음   |    | json | {"bikeId":"B17"}   | 400 | KEY_REQUIRED
            """)
    void 거절(String why, String key, String type, String body,
            int status, String code) {
        assertThat(post(key, "application/" + type, body))
                .hasStatus(status).bodyJson().isStrictlyEqualTo(Json.code(code));

        verify(desk, never()).approve(any());                       // 서비스를 부르지 않았어요
    }
    // #endregion

    @Test void 긴_키는_400이다() {
        assertThat(post("k".repeat(65), "application/json", Json.B17)).hasStatus(400).bodyJson().isStrictlyEqualTo("{\"code\":\"INVALID_INPUT\"}");
    }

    // #region number
    @Test void 글자_자리에_숫자를_넣으면() {
        when(desk.approve(any())).thenReturn(approved());
        MvcTestResult result = post("k1", "application/json", "{\"bikeId\":17}");
        System.out.println("  숫자 17을 보내면: " + result.getResponse().getStatus());
    }
    // #endregion

    // #region refused
    @ParameterizedTest
    @CsvSource({"KEY_REUSED, 409", "BIKE_UNAVAILABLE, 409", "BIKE_CHANGED, 409", "BIKE_NOT_FOUND, 404"})
    void 서비스의_거절이_상태와_코드로_바뀐다(Refused.Code code, int status) {
        when(desk.approve(any())).thenThrow(new Refused(code));
        assertThat(post("k1", "application/json", Json.B17))
                .hasStatus(status).bodyJson().isStrictlyEqualTo(Json.code(code.name()));
    }
    // #endregion

    MvcTestResult post(String key, String type, String body) {
        return Ask.approval(mvc, "A", "test-U1", key, type, body);
    }
    static Approval approved() { return new Approval("R1", new ApproveCommand("A", "U1", "k1", "B17"), 8); }
}

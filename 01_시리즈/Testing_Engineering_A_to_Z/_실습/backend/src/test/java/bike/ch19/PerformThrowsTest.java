package bike.ch19;

import bike.Json;
import bike.approval.ApprovalDesk;
import bike.security.SecurityConfig;
import bike.web.ApprovalController;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** perform으로 부르면 처리하지 못한 예외가 응답이 아니라 예외로 나와요. */
@WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
class PerformThrowsTest {
    @Autowired MockMvc mvc;
    @MockitoBean ApprovalDesk desk;

    // #region throws
    @Test void 처리하지_못한_예외가_그대로_튀어나온다() {
        when(desk.approve(any())).thenThrow(new IllegalStateException("DB 끊김"));
        var request = post("/tenants/A/approvals").header("Authorization", "Bearer test-U1")
                .header("Idempotency-Key", "k1").contentType("application/json").content(Json.B17);

        assertThrows(ServletException.class, () -> mvc.perform(request));       // 500이 아니에요
    }
    // #endregion
}

package bike.ch17

import bike.approval.*
import bike.security.SecurityConfig
import bike.web.ApprovalController
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.*

@WebMvcTest(ApprovalController::class)
@Import(SecurityConfig::class)
class KotlinContractTest(@Autowired val mvc: MockMvc) {
    @MockitoBean lateinit var desk: ApprovalDesk            // 스프링이 나중에 채워 줘요

    // #region kotlin
    @Test fun `올바른 요청은 201과 약속한 본문을 준다`() {
        val command = ApproveCommand("A", "U1", "k1", "B17")
        whenever(desk.approve(any())).thenReturn(Approval("R1", command, 8))

        mvc.post("/tenants/A/approvals") {
            header("Authorization", "Bearer test-U1")
            header("Idempotency-Key", "k1")
            contentType = MediaType.APPLICATION_JSON
            content = """{"bikeId":"B17"}"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.approvalId") { value("R1") }
            jsonPath("$.heldVersion") { value(8) }
        }
    }
    // #endregion
}

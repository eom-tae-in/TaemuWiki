package cafe

import com.ninjasquad.springmockk.MockkBean
import io.mockk.every
import kotlin.test.Test
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post

// region slice
@WebMvcTest(OrderController::class)
class OrderControllerTest(private val mvc: MockMvc) {
    @MockkBean
    private lateinit var orders: OrderService

    @Test
    fun aMissingOrderIs404() {
        every { orders.find(7) } returns null

        mvc.get("/orders/7").andExpect { status { isNotFound() } }
    }
// endregion

    private fun order(body: String): ResultActionsDsl = mvc.post("/orders") {
        contentType = MediaType.APPLICATION_JSON
        content = body
    }

    // region bodies
    @Test
    fun wrongBodiesNeverReachTheService() {
        val wrongBodies = listOf(
            """{"cups":2}""",
            """{"menu":null}""",
            """{"menu":" "}""",
            """{"menu":"차","cups":0}""",
        )
        for (body in wrongBodies) {
            order(body).andExpect { status { isBadRequest() } }
        }
    }

    @Test
    fun aMissingCupsMeansOne() {
        every { orders.place("차", 1) } returns Order("차", 1).apply { id = 1 }

        order("""{"menu":"차"}""").andExpect {
            status { isCreated() }
            jsonPath("$.cups") { value(1) }
        }
    }
    // endregion
}

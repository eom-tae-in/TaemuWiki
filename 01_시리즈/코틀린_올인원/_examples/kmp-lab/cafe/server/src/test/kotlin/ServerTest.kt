import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class ServerTest {
    @Test
    fun checksTheSameRule() = testApplication {
        application { orders() }
        assertEquals("받았어요", client.post("/orders/latte/2").bodyAsText())

        val refused = client.post("/orders/latte/30")
        assertEquals(HttpStatusCode.BadRequest, refused.status)
        assertEquals("한 번에 20잔까지예요", refused.bodyAsText())
    }
}

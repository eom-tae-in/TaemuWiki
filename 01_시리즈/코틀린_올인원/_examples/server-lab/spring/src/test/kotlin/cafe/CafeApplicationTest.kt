package cafe

import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.springframework.aop.support.AopUtils
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT
import org.springframework.http.ProblemDetail
import org.springframework.test.web.servlet.client.RestTestClient
import org.springframework.test.web.servlet.client.expectBody

// region all
@SpringBootTest(webEnvironment = RANDOM_PORT)
@AutoConfigureRestTestClient
class CafeApplicationTest(
    private val client: RestTestClient,
    private val orders: OrderService,
) {
    @Test
    fun anOrderGoesAllTheWay() {
        client.post().uri("/orders").body(NewOrder("모카", 2)).exchange()
            .expectStatus().isCreated
            .expectBody<OrderView>()
            .value { answer -> assertEquals("모카", answer?.menu) }
    }
// endregion

    @Test
    fun tooManyCupsGetTheReason() {
        client.post().uri("/orders").body(NewOrder("모카", 11)).exchange()
            .expectStatus().isBadRequest
            .expectBody<ProblemDetail>()
            .value { problem -> assertEquals("한 번에 10잔까지예요", problem?.detail) }
    }

    // region proxy
    @Test
    fun springStandsInFrontOfTheService() {
        assertFalse(Modifier.isFinal(OrderService::class.java.modifiers))
        assertEquals(OrderService::class.java, AopUtils.getTargetClass(orders))
        assertEquals("OrderService\$\$SpringCGLIB\$\$0", orders.javaClass.simpleName)
    }
    // endregion

    @Test
    fun twoWaysToWriteAPlaceholder(
        @Value("\${cafe.name}") escaped: String,
        @Value($$"${cafe.name}") twoDollars: String,
    ) {
        assertEquals("동네 카페", escaped)
        assertEquals("동네 카페", twoDollars)
    }
}

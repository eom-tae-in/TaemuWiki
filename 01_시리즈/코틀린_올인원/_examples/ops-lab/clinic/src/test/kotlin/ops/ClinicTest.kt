package ops

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class ClinicTest {
    @Test
    fun fixedShopFinishesEveryOrder() = runBlocking {
        val drinks = withTimeout(5.seconds) {
            listOf("라테", "모카", "차").map { async { makeOrderFixed(it) } }.awaitAll()
        }
        assertEquals(listOf("라테 완성", "모카 완성", "차 완성"), drinks)
    }

    @Test
    fun secretsStayOutOfLogs() {
        val payment = Payment(orderId = 7, card = Secret("4111-1111"), price = 4_500)
        assertEquals("Payment(orderId=7, card=***, price=4500)", "$payment")
    }

    @Test
    fun utcTimeIsTheSameMoment() {
        assertEquals(Instant.parse("2026-12-24T11:00:00Z"), Instant.parse("2026-12-24T20:00:00+09:00"))
    }
}

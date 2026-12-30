package web

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

class OrderDeskTest {
    private fun orderOn(slowness: Long, ticket: String?): Pair<String, List<String>> =
        OrderDesk(Duration.ofMillis(slowness)).use { desk ->
            val number = Phone(desk.port, patience = Duration.ofMillis(1_000)).order("라테", ticket)
            number to desk.made
        }

    // region retry
    @Test
    fun aRetryAfterSilenceOrdersTwice() {
        val (number, made) = orderOn(slowness = 1_200, ticket = null)
        assertEquals("2", number)
        assertEquals(listOf("라테", "라테"), made)
    }

    @Test
    fun theSameTicketOrdersOnce() {
        val (number, made) = orderOn(slowness = 1_200, ticket = "ticket-7")
        assertEquals("1", number)
        assertEquals(listOf("라테"), made)
    }
    // endregion

    @Test
    fun aQuickAnswerNeedsNoRetry() = assertEquals("1" to listOf("라테"), orderOn(slowness = 0, ticket = null))

    @Test
    fun theClientMayNeverKnow() = assertEquals("주문했는지 모르겠어요", orderOn(slowness = 2_500, ticket = null).first)
}

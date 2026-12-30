@file:OptIn(ExperimentalAtomicApi::class)

import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class TicketsTest {
    @Test
    fun atomicNeverLosesATicket() = runBlocking {
        val tickets = Tickets()
        sell(tickets)
        assertEquals(400_000, tickets.safe.load())
    }
}

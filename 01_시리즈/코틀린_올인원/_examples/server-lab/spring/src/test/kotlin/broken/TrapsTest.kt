package broken

import cafe.CafeApplication
import cafe.OrderRepository
import jakarta.servlet.Filter
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.slf4j.MDC
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.client.RestTestClient
import org.springframework.test.web.servlet.client.expectBody

@SpringBootTest(classes = [CafeApplication::class], webEnvironment = RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(Till::class, Receipts::class, Ledger::class, OrderNumberController::class, TrapsTest.Numbers::class)
class TrapsTest(
    private val till: Till,
    private val receipts: Receipts,
    private val ledger: Ledger,
    private val orders: OrderRepository,
    private val client: RestTestClient,
) {
    @TestConfiguration
    class Numbers {
        @Bean
        fun orderNumber() = Filter { request, response, chain ->
            MDC.putCloseable("order", "42").use { chain.doFilter(request, response) }
        }
    }

    // region final-test
    @Test
    fun aFinalFunctionRunsOnTheEmptyProxy() {
        assertEquals("동네 카페 열었어요", till.open())
        assertFailsWith<NullPointerException> { till.close() }
    }
    // endregion

    // region checked-test
    @Test
    fun ioExceptionsAreCommitted() {
        assertFailsWith<IOException> { receipts.print("남은 주문") }
        assertNotNull(orders.findFirstByMenu("남은 주문"))

        assertFailsWith<IOException> { receipts.printOrUndo("지운 주문") }
        assertNull(orders.findFirstByMenu("지운 주문"))
    }
    // endregion

    // region suspend-test
    @Test
    fun theAnnotationDoesNothingOnSuspend() {
        assertFailsWith<IllegalStateException> {
            runBlocking { ledger.writeThenFail("남은 장부") }
        }
        assertNotNull(orders.findFirstByMenu("남은 장부"))
    }
    // endregion

    // region mdc-test
    @Test
    fun theOrderNumberNeedsAnElement() {
        assertEquals("주문 null", ask("/lost"))
        assertEquals("주문 42", ask("/kept"))
    }
    // endregion

    private fun ask(path: String): String? =
        client.get().uri(path).exchange().expectBody<String>().returnResult().responseBody
}

package shop

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class OrdersTest {
    private val target = LoggerFactory.getLogger("shop.Orders") as Logger
    private val captured = ListAppender<ILoggingEvent>()

    @BeforeTest
    fun capture() {
        captured.start()
        target.addAppender(captured)
    }

    @AfterTest
    fun release() {
        target.detachAppender(captured)
        target.level = null
    }

    @Test
    fun suspiciousAmountWarns() {
        pay("A-18", 0)
        assertEquals(listOf(Level.WARN), captured.list.map { it.level })
    }

    @Test
    fun structuredValuesStayApart() {
        paid("A-17", 9000)
        val event = captured.list.single()
        assertEquals("결제 완료", event.message)
        assertEquals(mapOf<String, Any?>("orderId" to "A-17", "amount" to 9000), event.keyValuePairs.associate { it.key to it.value })
    }

    @Test
    fun contextNeedsACarrier() = runBlocking {
        ship("A-17")
        assertEquals(listOf("A-17", null, "A-17"), captured.list.map { it.mdcPropertyMap["orderId"] })
    }
}

class LazyMessageTest {
    private var built = 0

    private fun expensive(): String {
        built++
        return "아주 긴 목록"
    }

    @Test
    fun disabledLevelNeverBuildsTheMessage() {
        val target = LoggerFactory.getLogger("shop.lazy") as Logger
        val logger = KotlinLogging.logger("shop.lazy")
        target.level = Level.INFO
        logger.debug { expensive() }
        assertEquals(0, built)

        target.debug("목록 ${expensive()}") // 문자열을 먼저 만들어서 넘긴다
        assertEquals(1, built)
    }
}

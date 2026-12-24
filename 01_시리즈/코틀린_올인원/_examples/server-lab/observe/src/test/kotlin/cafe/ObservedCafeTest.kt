package cafe

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.AppenderBase
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.slf4j.MDC

/** "cafe" 로거가 남긴 줄을 모은다. */
private class Notebook : AppenderBase<ILoggingEvent>() {
    val lines = CopyOnWriteArrayList<String>()
    override fun append(event: ILoggingEvent) {
        lines += "${event.mdcPropertyMap["request"]} ${event.message}"
    }
}

class ObservedCafeTest {
    private val meters = PrometheusMeterRegistry(PrometheusConfig.DEFAULT)
    private val notebook = Notebook().apply {
        start()
        (LoggerFactory.getLogger("cafe") as Logger).addAppender(this)
    }

    @Test
    fun everyLineCarriesItsRequest() = testApplication {
        application { observe(meters); routing { menu() } }

        coroutineScope {
            launch { client.get("/menu/latte") { header("X-Request-ID", "a-1") } }
            launch { client.get("/menu/mocha") { header("X-Request-ID", "b-2") } }
        }

        val expected = listOf("값을 물어봐요", "값을 알아냈어요")
        assertEquals(expected.map { "a-1 $it" }, notebook.lines.filter { "a-1" in it })
        assertEquals(expected.map { "b-2 $it" }, notebook.lines.filter { "b-2" in it })
        notebook.lines.forEach { println("== $it") }
    }

    @Test
    fun strangeNumbersAreReplaced() = testApplication {
        application { observe(meters); routing { menu() } }

        val answer = client.get("/menu/latte") { header("X-Request-ID", "A B") }
        assertNotEquals("A B", answer.headers["X-Request-ID"])
        assertEquals(36, answer.headers["X-Request-ID"]?.length)
    }

    // region routes
    @Test
    fun metricsRememberTheShapeOfTheAddress() = testApplication {
        application { observe(meters); routing { menu() } }

        listOf("/menu/latte", "/menu/mocha", "/no-1", "/no-2")
            .forEach { client.get(it) }

        val routes = meters.find("ktor.http.server.requests").timers()
            .map { it.id.getTag("route") to it.count() }
        assertEquals(setOf("/menu/{name}" to 2L, "n/a" to 2L), routes.toSet())
    }
    // endregion

    // region background
    @Test
    fun workSentOutsideForgetsTheNumber(): Unit = runBlocking {
        val outside = CoroutineScope(Dispatchers.Default)   // 요청의 밖

        withContext(MDCContext(mapOf("request" to "a-1"))) {
            outside.launch { assertEquals(null, MDC.get("request")) }.join()
            outside.launch(MDCContext()) {
                assertEquals("a-1", MDC.get("request"))
            }.join()
        }
    }
    // endregion
}

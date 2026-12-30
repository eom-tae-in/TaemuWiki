package cafe

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import java.util.concurrent.TimeUnit.MILLISECONDS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class MeasuringTest {
    private val meters = SimpleMeterRegistry()
    private val exporter = InMemorySpanExporter.create()
    private val tracer = SdkTracerProvider.builder()
        .addSpanProcessor(SimpleSpanProcessor.create(exporter))
        .build()
        .get("cafe")

    @Test
    fun waitingIsMeasuredToo(): Unit = runBlocking {
        meters.timed("price") { delay(50) }

        val timer = meters.get("price").tag("outcome", "ok").timer()
        assertTrue(timer.totalTime(MILLISECONDS) >= 50)
    }

    @Test
    fun cancellationHasItsOwnLabel(): Unit = runBlocking {
        assertFailsWith<TimeoutCancellationException> {
            withTimeout(20) { meters.timed("price") { delay(1000) } }
        }
        assertEquals(1, meters.get("price").tag("outcome", "cancelled").timer().count())
    }

    // region flow
    private fun orders(): Flow<String> = flow { delay(100); emit("라테") }

    @Test
    fun measuringAFunctionThatReturnsAFlow(): Unit = runBlocking {
        val timer = meters.timer("orders")

        val orders = timer.recordCallable { orders() }!!
        orders.collect()
        assertTrue(timer.totalTime(MILLISECONDS) < 50)   // 100ms를 기다렸는데도
    }
    // endregion

    private fun parents(): Map<String, String?> {
        val spans = exporter.finishedSpanItems
        val names = spans.associate { it.spanId to it.name }
        return spans.associate { it.name to names[it.parentSpanId] }
    }

    // region tree
    @Test
    fun spansFormATree(): Unit = runBlocking {
        tracer.span("주문") {
            launch { tracer.span("값") { delay(20) } }
            launch { tracer.span("재고") { delay(20) } }
        }
        assertEquals("주문", parents()["값"])
        assertEquals("주문", parents()["재고"])
    }
    // endregion

    // region mixed
    @Test
    fun aGuestJoinsAnotherGuestsTrace(): Unit = runBlocking {
        launch {
            val first = tracer.spanBuilder("첫 손님").startSpan()
            first.makeCurrent().use { delay(20) }   // 켜 둔 채로 스레드를 놓는다
            first.end()
        }
        launch {
            tracer.spanBuilder("둘째 손님").startSpan().end()
        }.join()
        delay(50)
        assertEquals("첫 손님", parents()["둘째 손님"])
    }
    // endregion

    @Test
    fun thePoolReportsItsQueue() {
        val config = HikariConfig().apply {
            jdbcUrl = "jdbc:h2:mem:observed"
            maximumPoolSize = 2
            metricRegistry = meters
        }
        HikariDataSource(config).use { pool ->
            pool.connection.use { }
            assertEquals(1, meters.get("hikaricp.connections.acquire").timer().count())
            assertEquals(0.0, meters.get("hikaricp.connections.pending").gauge().value())
        }
    }
}

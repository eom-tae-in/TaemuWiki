package ops

import io.micrometer.core.instrument.MeterRegistry
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.TimeSource
import kotlin.time.toJavaDuration

// region meters
class OrderMeters(private val registry: MeterRegistry) {
    private val inFlight = AtomicInteger()

    init {
        registry.gauge("orders.in.flight", inFlight)
    }

    suspend fun <T> measured(kind: String, work: suspend () -> T): T {
        val started = TimeSource.Monotonic.markNow()
        inFlight.incrementAndGet()
        var result = "실패"
        try {
            return work().also { result = "성공" }
        } finally {
            inFlight.decrementAndGet()
            registry.timer("orders", "kind", kind, "result", result)
                .record(started.elapsedNow().toJavaDuration())
        }
    }
}
// endregion

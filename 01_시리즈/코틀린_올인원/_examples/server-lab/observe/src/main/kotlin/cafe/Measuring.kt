package cafe

import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import io.opentelemetry.api.trace.StatusCode
import io.opentelemetry.api.trace.Tracer
import io.opentelemetry.extension.kotlin.asContextElement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext

// region timed
suspend fun <T> MeterRegistry.timed(
    name: String,
    block: suspend () -> T,
): T {
    val sample = Timer.start(this)
    var outcome = "ok"
    try {
        return block()
    } catch (cancelled: CancellationException) {
        outcome = "cancelled"
        throw cancelled
    } catch (failure: Throwable) {
        outcome = "error"
        throw failure
    } finally {
        sample.stop(timer(name, "outcome", outcome))
    }
}
// endregion

// region span
suspend fun <T> Tracer.span(
    name: String,
    block: suspend CoroutineScope.() -> T,
): T {
    val span = spanBuilder(name).startSpan()
    try {
        return withContext(span.asContextElement(), block)
    } catch (failure: Throwable) {
        span.setStatus(StatusCode.ERROR)
        throw failure
    } finally {
        span.end()
    }
}
// endregion

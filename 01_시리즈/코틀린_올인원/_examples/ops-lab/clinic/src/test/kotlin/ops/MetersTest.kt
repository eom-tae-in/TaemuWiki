package ops

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class MetersTest {
    private val registry = SimpleMeterRegistry()
    private val meters = OrderMeters(registry)

    // region gauge
    @Test
    fun stuckOrdersStayInFlight() = runTest {
        val beans = CompletableDeferred<Unit>()
        repeat(3) { launch { meters.measured("라테") { beans.await() } } }
        runCurrent()
        assertEquals(3.0, registry.get("orders.in.flight").gauge().value())

        beans.complete(Unit)
        runCurrent()
        assertEquals(0.0, registry.get("orders.in.flight").gauge().value())
    }
    // endregion

    @Test
    fun failuresAreCountedApart() = runTest {
        meters.measured("라테") { "완성" }
        assertFailsWith<IllegalStateException> { meters.measured("라테") { error("원두 없음") } }

        assertEquals(1, registry.get("orders").tag("result", "성공").timer().count())
        assertEquals(1, registry.get("orders").tag("result", "실패").timer().count())
    }
}

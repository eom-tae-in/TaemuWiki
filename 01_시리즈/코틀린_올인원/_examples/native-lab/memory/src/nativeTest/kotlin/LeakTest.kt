@file:OptIn(NativeRuntimeApi::class, ExperimentalNativeApi::class)

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.ref.WeakReference
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LeakTest {
    // region leak
    private fun visit(closes: Boolean): WeakReference<Screen> {
        val screen = Screen()
        OrderFeed.open(screen)
        if (closes) OrderFeed.close(screen)
        return WeakReference(screen)
    }

    @Test
    fun closedScreenIsCollected() {
        val screen = visit(closes = true)
        GC.collect()
        assertNull(screen.value)
    }

    @Test
    fun forgottenScreenStays() {
        val screen = visit(closes = false)
        GC.collect()
        assertNotNull(screen.value)
    }
    // endregion
}

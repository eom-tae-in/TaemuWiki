@file:OptIn(NativeRuntimeApi::class, ExperimentalNativeApi::class)

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.ref.WeakReference
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import platform.Foundation.NSMutableArray

class CycleTest {
    // region cycle
    class Box { var inside: Any? = null }

    private fun kotlinCycle(): WeakReference<Box> {
        val box = Box()
        box.inside = Box().also { it.inside = box }
        return WeakReference(box)
    }

    private fun appleCycle(): WeakReference<Box> {
        val box = Box()
        box.inside = NSMutableArray().also { it.addObject(box) }
        return WeakReference(box)
    }

    @Test
    fun kotlinCycleIsCollected() {
        val box = kotlinCycle()
        GC.collect()
        assertNull(box.value)
    }

    @Test
    fun appleCycleStays() {
        val box = appleCycle()
        repeat(3) { GC.collect() }
        assertNotNull(box.value)
    }
    // endregion
}

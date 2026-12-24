package libs

import kotlinx.atomicfu.AtomicInt
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.loop
import kotlinx.atomicfu.update
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch

// region counter
class VisitorCounter {
    private val inside = atomic(0)

    fun enter(): Int = inside.incrementAndGet()

    fun leave() = inside.update { now -> if (now > 0) now - 1 else 0 }
}
// endregion

// region stdlib
@OptIn(ExperimentalAtomicApi::class)
class StandardCounter {
    private val inside = kotlin.concurrent.atomics.AtomicInt(0)

    fun enter(): Int = inside.incrementAndFetch()
}
// endregion

// region seats
class SeatMap(private val limit: Int) {
    private val _taken = atomic(0)
    val taken: Int by _taken

    fun sit(): Boolean = _taken.addUpTo(limit)

    private inline fun AtomicInt.addUpTo(max: Int): Boolean {
        loop { now ->
            if (now >= max) return false
            if (compareAndSet(now, now + 1)) return true
        }
    }
}
// endregion

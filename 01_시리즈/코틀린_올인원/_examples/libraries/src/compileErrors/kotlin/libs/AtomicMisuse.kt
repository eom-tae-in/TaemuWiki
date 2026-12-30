package libs

import kotlinx.atomicfu.AtomicInt
import kotlinx.atomicfu.atomic

// region misuse
class Desk {
    private val waiting = atomic(0)
    val shown = atomic(0) // ❌ 컴파일 오류(PUBLIC_ATOMICS_ARE_FORBIDDEN)

    fun call(): Int {
        val copy = waiting // ❌ 컴파일 오류(ATOMIC_LOCALS_ARE_FORBIDDEN, ATOMIC_PROPERTY_ACCESS_WITHOUT_OPERATION)
        return copy.decrementAndGet()
    }

    fun pass() = bump(waiting) // ❌ 컴파일 오류(ATOMIC_PROPERTY_ACCESS_WITHOUT_OPERATION)
}

fun bump(number: AtomicInt): Int = number.incrementAndGet() // ❌ 컴파일 오류(ATOMIC_VALUE_PARAMETERS_ARE_FORBIDDEN)
// endregion

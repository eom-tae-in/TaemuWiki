// 노트: 32-02_원자적_연산_API와_선택_기준
@file:OptIn(ExperimentalAtomicApi::class)

package conc.sharing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.plusAssign
import kotlin.concurrent.atomics.update
import kotlin.concurrent.atomics.updateAndFetch

// region crowd
/** 코루틴 여럿이 같은 일을 여러 번 되풀이한다 */
suspend fun crowd(on: CoroutineDispatcher, coroutines: Int = 100, times: Int = 1000, action: suspend () -> Unit) =
    withContext(on) {
        repeat(coroutines) { launch { repeat(times) { action() } } }
    }
// endregion

// region counters
suspend fun countPlainly(on: CoroutineDispatcher): Int {
    var visitors = 0
    crowd(on) { visitors++ }
    return visitors
}

suspend fun countAtomically(on: CoroutineDispatcher): Int {
    val visitors = AtomicInt(0)
    crowd(on) { visitors += 1 }
    return visitors.load()
}
// endregion

// region names
fun atomicNames(): List<String> {
    val seats = AtomicInt(10)
    return listOf(
        "fetchAndAdd(5) = ${seats.fetchAndAdd(5)}",
        "addAndFetch(5) = ${seats.addAndFetch(5)}",
        "exchange(1) = ${seats.exchange(1)}",
        "compareAndSet(9, 0) = ${seats.compareAndSet(9, 0)}",
        "compareAndSet(1, 0) = ${seats.compareAndSet(1, 0)}",
        "load() = ${seats.load()}",
    )
}
// endregion

// region seats
class SeatCounter(seats: Int) {
    private val left = AtomicInt(seats)

    fun take(): Boolean {
        while (true) {
            val seen = left.load()
            if (seen == 0) return false
            if (left.compareAndSet(seen, seen - 1)) return true
        }
    }
}
// endregion

// region busiest
class Busiest {
    private val most = AtomicInt(0)

    fun record(visitors: Int): Int = most.updateAndFetch { maxOf(it, visitors) }
}
// endregion

// region sales
data class Sales(val count: Int = 0, val amount: Int = 0)

class SalesBoard {
    private val sales = AtomicReference(Sales())

    fun sold(price: Int) = sales.update { it.copy(count = it.count + 1, amount = it.amount + price) }

    fun now(): Sales = sales.load()
}
// endregion

// region by-reference
fun comparesReferences(): List<Boolean> {
    val first = Sales(1, 700)
    val sales = AtomicReference(first)
    return listOf(
        sales.compareAndSet(Sales(1, 700), Sales()),
        sales.compareAndSet(first, Sales()),
    )
}
// endregion

// region state-flow
class SalesState {
    private val state = MutableStateFlow(Sales())

    fun sold(price: Int) = state.update { it.copy(count = it.count + 1, amount = it.amount + price) }

    fun now(): Sales = state.value
}
// endregion

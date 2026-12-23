// StateFlow — 지금 값을 늘 하나 들고 있는 흐름
package conc.hot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region scoreboard
class Scoreboard {
    private val _score = MutableStateFlow(0)
    val score: StateFlow<Int> = _score.asStateFlow()

    fun goal() = _score.update { it + 1 }
}
// endregion

// region read-now
suspend fun readNow(): List<Int> {
    val board = Scoreboard()
    val before = board.score.value
    board.goal()
    board.goal()
    return listOf(before, board.score.value, board.score.first())
}
// endregion

// region cart
data class Cart(val items: List<String> = emptyList(), val coupon: Boolean = false)

class CartModel {
    private val _cart = MutableStateFlow(Cart())
    val cart: StateFlow<Cart> = _cart.asStateFlow()

    fun add(item: String) = _cart.update { it.copy(items = it.items + item) }

    fun useCoupon() = _cart.update { it.copy(coupon = true) }
}
// endregion

/** scope 안에서 흐름을 보며 받은 값을 적는다 */
private fun <T> CoroutineScope.record(flow: Flow<T>, into: MutableList<String>) =
    flow.onEach { into += it.toString() }.launchIn(this)

// region mutable-trap
suspend fun mutableTrap(): List<String> = coroutineScope {
    val seen = mutableListOf<String>()
    val items = MutableStateFlow(mutableListOf("사과"))
    val watching = record(items, seen)
    delay(10.milliseconds)
    items.value.add("배")
    items.value = items.value
    delay(10.milliseconds)
    watching.cancel()
    seen
}
// endregion

// region immutable
suspend fun immutableList(): List<String> = coroutineScope {
    val seen = mutableListOf<String>()
    val items = MutableStateFlow(listOf("사과"))
    val watching = record(items, seen)
    delay(10.milliseconds)
    items.update { it + "배" }
    delay(10.milliseconds)
    watching.cancel()
    seen
}
// endregion

// region derived
fun total(home: StateFlow<Int>, away: StateFlow<Int>): Flow<String> =
    combine(home, away) { ours, theirs -> "$ours : $theirs" }
// endregion

suspend fun derivedScores(): List<String> = coroutineScope {
    val home = Scoreboard()
    val away = Scoreboard()
    val seen = mutableListOf<String>()
    val watching = record(total(home.score, away.score), seen)
    delay(10.milliseconds)
    home.goal()
    delay(10.milliseconds)
    away.goal()
    delay(10.milliseconds)
    watching.cancel()
    seen
}

// region never-ends
suspend fun neverEnds(log: MutableList<String>) = coroutineScope {
    val score = MutableStateFlow(3)
    val watching = launch {
        score.collect { log += "점수 $it" }
        log += "경기 끝"
    }
    delay(1000.milliseconds)
    log += "아직 보는 중: ${watching.isActive}"
    watching.cancel()
}
// endregion

// region wait-until
suspend fun waitForWin(score: StateFlow<Int>): Int = score.first { it >= 3 }
// endregion

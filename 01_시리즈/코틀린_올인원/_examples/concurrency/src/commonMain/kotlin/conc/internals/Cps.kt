// 노트: 28-01_연속_전달_스타일(CPS)
package conc.internals

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume

// region direct
fun pickBeans() = "콩"

fun grind(beans: String) = "$beans 가루"

fun brew(powder: String) = "$powder 커피"

fun makeCoffee(): String {
    val beans = pickBeans()
    val powder = grind(beans)
    return brew(powder)
}
// endregion

// region by-hand
fun pickBeansThen(next: (String) -> Unit) = next("콩")

fun grindThen(beans: String, next: (String) -> Unit) = next("$beans 가루")

fun brewThen(powder: String, next: (String) -> Unit) = next("$powder 커피")

fun makeCoffeeThen(next: (String) -> Unit) =
    pickBeansThen { beans ->
        grindThen(beans) { powder ->
            brewThen(powder, next)
        }
    }
// endregion

// region late
class Grinder {
    private var waiting: (() -> Unit)? = null

    fun grindThen(beans: String, next: (String) -> Unit) {
        waiting = { next("$beans 가루") }
    }

    fun finish() {
        waiting?.invoke()
        waiting = null
    }
}

fun lateCoffee(): List<String> {
    val log = mutableListOf<String>()
    val grinder = Grinder()
    grinder.grindThen("콩") { powder -> log += brew(powder) }
    log += "바깥은 다른 일"
    grinder.finish()
    return log
}
// endregion

// region with-continuation
fun grindThen(beans: String, next: Continuation<String>) = next.resume("$beans 가루")

fun coffeeWithContinuation(): String {
    var result = ""
    grindThen("콩", Continuation(EmptyCoroutineContext) { powder -> result = brew(powder.getOrThrow()) })
    return result
}
// endregion

// region suspending
suspend fun coffee(grinder: SlowGrinder): String {
    val powder = grinder.grind("콩")
    return brew(powder)
}

class SlowGrinder {
    private val pauser = Pauser()

    suspend fun grind(beans: String): String {
        pauser.pause()
        return "$beans 가루"
    }

    fun finish() = pauser.resumeOnce()
}
// endregion

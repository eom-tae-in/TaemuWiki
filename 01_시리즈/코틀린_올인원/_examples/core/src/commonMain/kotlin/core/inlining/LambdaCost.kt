// 노트: 17-01_람다의_런타임_비용
package core.inlining

// region by-hand
fun sumByHand(limit: Int, step: Int): Int {
    var total = 0
    for (number in 1..limit) total += number * step
    return total
}
// endregion

// region with-lambda
fun repeatCalling(times: Int, action: (Int) -> Unit) {
    for (number in 1..times) action(number)
}

fun sumWithLambda(limit: Int, step: Int): Int {
    var total = 0
    repeatCalling(limit) { total += it * step }
    return total
}
// endregion

// region as-objects
class IntBox(var value: Int)

class AddStep(private val total: IntBox, private val step: Int) {
    fun call(number: Int) {
        total.value += number * step
    }
}

fun repeatWithObject(times: Int, action: AddStep) {
    for (number in 1..times) action.call(number)
}

fun sumWithObjects(limit: Int, step: Int): Int {
    val total = IntBox(0)
    repeatWithObject(limit, AddStep(total, step))
    return total.value
}
// endregion

// region identity
fun constantLambda(): () -> Int = { 1 }

fun capturingLambda(number: Int): () -> Int = { number }

fun sameObjects(): Pair<Boolean, Boolean> =
    (constantLambda() === constantLambda()) to (capturingLambda(1) === capturingLambda(1))
// endregion

// region outside-loop
fun sendAll(names: List<String>, greeting: String, send: ((String) -> String) -> Unit) {
    val decorate: (String) -> String = { "$greeting, $it" }
    for (name in names) send(decorate)
}
// endregion

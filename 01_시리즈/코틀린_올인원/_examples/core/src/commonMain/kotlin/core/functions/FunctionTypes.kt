// 노트: 12-04_함수_타입
package core.functions

// region values
val double: (Int) -> Int = { it * 2 }
val shout: (String) -> String = String::uppercase
val now: () -> Int = { 9 }

fun useValues(): List<Any> = listOf(double(21), shout("kotlin"), now())
// endregion

// region pass-around
fun priceRule(grade: String): (Int) -> Int = when (grade) {
    "VIP" -> { price -> price * 80 / 100 }
    "일반" -> { price -> price }
    else -> { price -> price + 1_000 }
}

fun total(prices: List<Int>, rule: (Int) -> Int): Int {
    var sum = 0
    for (price in prices) sum += rule(price)
    return sum
}
// endregion

// region in-a-map
val operations: Map<String, (Int, Int) -> Int> = mapOf(
    "+" to { a, b -> a + b },
    "-" to { a, b -> a - b },
    "x" to { a, b -> a * b },
)

fun calculate(a: Int, sign: String, b: Int): Int? = operations[sign]?.invoke(a, b)
// endregion

// region nullable-function
class DownloadButton(private val onDone: ((String) -> Unit)? = null) {
    fun finish(file: String): Boolean {
        onDone?.invoke(file)                 // 함수가 없으면 부르지 않는다
        return onDone != null
    }
}
// endregion

// region returning-functions
val adder: (Int) -> (Int) -> Int = { a -> { b -> a + b } }

fun addTwice(): List<Int> {
    val addTen = adder(10)                   // (Int) -> Int
    return listOf(addTen(5), adder(1)(2))
}
// endregion

// region substitution
fun describeAll(names: List<String>, describe: (String) -> Any): List<Any> {
    val result = mutableListOf<Any>()
    for (name in names) result += describe(name)
    return result
}

fun substitution(): List<Any> {
    val lengthOfAnything: (Any) -> Int = { it.toString().length }
    return describeAll(listOf("다온", "kotlin"), lengthOfAnything)   // (Any) -> Int를 (String) -> Any 자리에
}
// endregion

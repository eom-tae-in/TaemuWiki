// 노트: 50-01, 50-02. 인라인 함수와 람다가 디버거와 스택에 어떻게 보이는지.
package cafe

// region inline
inline fun <T> measured(name: String, block: () -> T): T {
    val start = System.nanoTime()
    val result = block()
    println("$name ${(System.nanoTime() - start) / 1_000_000}ms")
    return result
}

fun cheapest(prices: List<Int>): Int = measured("가장 싼 값") {
    prices.filter { it > 0 }.min()
}
// endregion

fun main() {
    println(cheapest(listOf(4500, 0, 2000)))
}

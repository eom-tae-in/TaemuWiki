// 노트: 50-02. 같은 자리에서 자주 터지는 예외는 JVM이 스택 없이 던진다.
package cafe

// region fast-throw
fun priceAt(prices: IntArray, index: Int): Int = prices[index]

fun main() {
    val prices = intArrayOf(4500, 2000)
    for (attempt in 1..200_000) {
        try {
            priceAt(prices, 7)
        } catch (error: ArrayIndexOutOfBoundsException) {
            if (error.stackTrace.isEmpty()) {
                println("$attempt 번째부터 스택이 없어요: $error")
                return
            }
        }
    }
    println("끝까지 스택이 있어요")
}
// endregion

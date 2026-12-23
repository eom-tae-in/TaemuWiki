// 노트: 40-01_JVM_기초
package interop.jvm

// region warm-up
fun digitSum(limit: Int): Int {
    var sum = 0
    for (number in 1..limit) sum += number % 10
    return sum
}

fun averageNanos(calls: Int): Long {
    val start = System.nanoTime()
    repeat(calls) { digitSum(1_000) }
    return (System.nanoTime() - start) / calls
}
// endregion

fun main() {
    println("처음 10번: 한 번에 ${averageNanos(10)}ns")
    repeat(20) { averageNanos(1_000) }
    println("2만 번 뒤 10번: 한 번에 ${averageNanos(10)}ns")
}

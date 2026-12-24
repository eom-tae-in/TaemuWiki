// 노트: 40-07_JVM_메모리와_GC
package interop.jvm

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory

// region counter
private val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean

fun allocatedBytes(work: () -> Unit): Long {
    val before = threads.currentThreadAllocatedBytes
    work()
    return threads.currentThreadAllocatedBytes - before
}
// endregion

// region numbers
fun boxedNumbers(count: Int): List<Int> = List(count) { it }

fun primitiveNumbers(count: Int): IntArray = IntArray(count) { it }
// endregion

// region chain
fun priceByList(prices: List<Int>): Int =
    prices.map { it * 9 / 10 }.filter { it >= 3_000 }.sum()

fun priceBySequence(prices: List<Int>): Int =
    prices.asSequence().map { it * 9 / 10 }.filter { it >= 3_000 }.sum()

fun priceByLoop(prices: List<Int>): Int {
    var total = 0
    for (price in prices) {
        val discounted = price * 9 / 10
        if (discounted >= 3_000) total += discounted
    }
    return total
}
// endregion

// region vanish
data class Spot(val x: Int, val y: Int)

fun distance(x: Int, y: Int): Int {
    val spot = Spot(x, y)
    return spot.x + spot.y
}

fun walk(steps: Int): Int {
    var total = 0
    for (step in 1..steps) total += distance(step, step)
    return total
}
// endregion

// region lambda
fun greetings(names: List<String>): List<() -> String> = names.map { name -> { "안녕 $name" } }

fun sameGreetings(names: List<String>): List<() -> String> = names.map { { "안녕" } }
// endregion

// region text
fun joinByPlus(words: List<String>): String {
    var line = ""
    for (word in words) line += word
    return line
}

fun joinByBuilder(words: List<String>): String = buildString {
    for (word in words) append(word)
}
// endregion

private fun report(name: String, work: () -> Unit) {
    repeat(3) { allocatedBytes(work) }
    println("$name: ${"%,d".format(allocatedBytes(work))}바이트")
}

fun main() {
    val prices = List(10_000) { 3_000 + it }
    val words = List(1_000) { "단어" }
    report("List<Int> 만 개") { boxedNumbers(10_000) }
    report("IntArray 만 개") { primitiveNumbers(10_000) }
    report("컬렉션 연산") { priceByList(prices) }
    report("시퀀스") { priceBySequence(prices) }
    report("반복문") { priceByLoop(prices) }
    report("캡처한 람다 천 개") { greetings(words) }
    report("캡처 없는 람다 천 개") { sameGreetings(words) }
    report("+로 잇기") { joinByPlus(words) }
    report("buildString") { joinByBuilder(words) }
    println("walk 처음: ${"%,d".format(allocatedBytes { walk(1_000) })}바이트")
    repeat(20_000) { walk(1_000) }
    println("walk 2만 번 뒤: ${"%,d".format(allocatedBytes { walk(1_000) })}바이트")
}

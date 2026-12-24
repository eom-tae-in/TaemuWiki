package ops

import java.lang.management.ManagementFactory
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.measureTime

// region cost
data class Cost(val wall: Duration, val cpu: Duration)

fun costOf(work: () -> Unit): Cost {
    val threads = ManagementFactory.getThreadMXBean()
    val before = threads.currentThreadCpuTime   // CPU를 쓴 시간
    val wall = measureTime(work)                // 벽시계의 시간
    return Cost(wall, (threads.currentThreadCpuTime - before).nanoseconds)
}
// endregion

// region works
fun askDatabase() = Thread.sleep(100)   // 답을 기다린다

fun countPrimes(limit: Int = 60_000): Int =   // 계산한다
    (2..limit).count { n -> (2..<n).none { n % it == 0 } }
// endregion

fun main() {
    repeat(3) { costOf(::askDatabase); countPrimes() }     // 처음 도는 몫은 버린다
    println("기다림 ${costOf(::askDatabase)}")
    println("계산   ${costOf { countPrimes() }}")
}

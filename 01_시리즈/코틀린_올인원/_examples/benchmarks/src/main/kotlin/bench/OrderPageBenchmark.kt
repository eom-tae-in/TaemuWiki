// 노트: 62-13_리스트보다_느린_시퀀스
package bench

import kotlinx.benchmark.Benchmark
import kotlinx.benchmark.BenchmarkMode
import kotlinx.benchmark.BenchmarkTimeUnit
import kotlinx.benchmark.Blackhole
import kotlinx.benchmark.Measurement
import kotlinx.benchmark.Mode
import kotlinx.benchmark.OutputTimeUnit
import kotlinx.benchmark.Param
import kotlinx.benchmark.Scope
import kotlinx.benchmark.Setup
import kotlinx.benchmark.State
import kotlinx.benchmark.Warmup

class PageOrder(val guest: String, val paid: Boolean, val total: Int)

@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(BenchmarkTimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = BenchmarkTimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = BenchmarkTimeUnit.SECONDS)
class OrderPageBenchmark {
    /** alone: 이 코드만 돈다. busy: 다른 시퀀스들도 도는 진짜 앱처럼 만든다 */
    @Param("alone", "busy")
    var app = ""
    private val orders = List(200) { PageOrder(guest = " 손님$it ", paid = it % 4 != 0, total = 3_000 + it) }

    @Setup
    fun prepare() { if (app == "busy") repeat(20_000) { otherScreens(orders.take(20)) } }

    // region one-step
    @Benchmark
    fun names(): List<String> = orders.map { it.guest }

    @Benchmark
    fun namesAsSequence(): List<String> = orders.asSequence().map { it.guest }.toList()
    // endregion

    // region total
    @Benchmark
    fun total(): Int =
        orders.filter { it.paid }.map { it.total }.sum()

    @Benchmark
    fun totalAsSequence(): Int =
        orders.asSequence().filter { it.paid }.map { it.total }.sum()

    @Benchmark
    fun totalInOneStep(): Int = orders.sumOf { if (it.paid) it.total else 0 }
    // endregion

    // region page
    @Benchmark
    fun page(out: Blackhole) = out.show(orders.filter { "손님1" in it.guest.trim() })

    @Benchmark
    fun pageAsSequence(out: Blackhole) = out.show(orders.asSequence().filter { "손님1" in it.guest.trim() })
    // endregion

    // region show
    private fun Blackhole.show(found: List<PageOrder>) {
        consume(found.size)
        consume(found.sumOf { it.total })
        found.take(10).forEach { consume(it) }
    }

    private fun Blackhole.show(found: Sequence<PageOrder>) {
        consume(found.count())
        consume(found.sumOf { it.total })
        found.take(10).forEach { consume(it) }
    }
    // endregion
}

/** 같은 앱의 다른 화면들. 시퀀스의 안쪽 코드가 여러 람다를 만나게 한다 */
private fun otherScreens(orders: List<PageOrder>): Int =
    orders.asSequence().map { it.total }.filter { it > 3_005 }.sum() +
        orders.asSequence().map { it.guest }.filter { it.length > 4 }.count() +
        orders.asSequence().filter { !it.paid }.map { it.total * 2 }.sum() +
        orders.asSequence().map { it.total / 10 }.filter { it % 2 == 0 }.toList().size

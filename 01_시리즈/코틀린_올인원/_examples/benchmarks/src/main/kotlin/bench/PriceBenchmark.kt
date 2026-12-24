// 노트: 40-08_JVM_성능_분석과_벤치마크
package bench

import kotlinx.benchmark.Benchmark
import kotlinx.benchmark.BenchmarkMode
import kotlinx.benchmark.BenchmarkTimeUnit
import kotlinx.benchmark.Measurement
import kotlinx.benchmark.Mode
import kotlinx.benchmark.OutputTimeUnit
import kotlinx.benchmark.Param
import kotlinx.benchmark.Scope
import kotlinx.benchmark.Setup
import kotlinx.benchmark.State
import kotlinx.benchmark.Warmup

// region price
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(BenchmarkTimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = BenchmarkTimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = BenchmarkTimeUnit.SECONDS)
class PriceBenchmark {
    @Param("10", "10000")
    var count = 0
    private var prices = emptyList<Int>()

    @Setup
    fun prepare() { prices = List(count) { 3_000 + it } }

    @Benchmark
    fun byList(): Int = prices.map { it * 9 / 10 }.filter { it >= 3_000 }.sum()

    @Benchmark
    fun bySequence(): Int = prices.asSequence().map { it * 9 / 10 }.filter { it >= 3_000 }.sum()
}
// endregion

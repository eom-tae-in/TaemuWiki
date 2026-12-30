// 노트: 40-08_JVM_성능_분석과_벤치마크
package bench

import kotlinx.benchmark.Benchmark
import kotlinx.benchmark.BenchmarkMode
import kotlinx.benchmark.BenchmarkTimeUnit
import kotlinx.benchmark.Measurement
import kotlinx.benchmark.Mode
import kotlinx.benchmark.OutputTimeUnit
import kotlinx.benchmark.Scope
import kotlinx.benchmark.State
import kotlinx.benchmark.Warmup

// region mix
fun mix(seed: Int): Int {
    var value = seed
    repeat(20) { value = value * 31 + (value ushr 7) }
    return value
}
// endregion

@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(BenchmarkTimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = BenchmarkTimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = BenchmarkTimeUnit.SECONDS)
class TrapBenchmark {
    // region traps
    private var seed = 42

    @Benchmark
    fun nothing() {}

    @Benchmark
    fun thrownAway() { val unused = mix(seed) }

    @Benchmark
    fun knownInput(): Int = mix(42)

    @Benchmark
    fun measured(): Int = mix(seed)
    // endregion
}

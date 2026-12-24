// 노트: 38-05_kotlinx-benchmark_사용법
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
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

// region playlist
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(BenchmarkTimeUnit.MICROSECONDS)
class PlaylistBenchmark {
    @Param("10", "1000", "100000")
    var size = 0
    private var plain = emptyList<Int>()
    private var shared: PersistentList<Int> = persistentListOf()

    @Setup
    fun prepare() {
        plain = List(size) { it }
        shared = plain.toPersistentList()
    }

    @Benchmark
    fun copyThenAdd(): List<Int> = plain + 1
    // endregion

    // region rest
    @Benchmark
    fun shareThenAdd(): List<Int> = shared.adding(1)

    @Benchmark
    fun sumPlain(): Int = plain.sum()

    @Benchmark
    fun sumShared(): Int = shared.sum()
}
// endregion

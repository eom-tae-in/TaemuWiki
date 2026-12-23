package conc.testing

import conc.sharing.SeatCounter
import org.jetbrains.lincheck.Lincheck
import org.jetbrains.lincheck.LincheckSettings
import org.jetbrains.lincheck.LincheckSettings.MemoryModel
import org.jetbrains.lincheck.datastructures.Operation
import kotlin.concurrent.Volatile
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LincheckTest {
    // region counter
    private fun countTogether() = Lincheck.runConcurrentTest {
        var visitors = 0
        val first = thread { visitors++ }
        val second = thread { visitors++ }
        first.join()
        second.join()
        assertEquals(2, visitors)
    }
    // endregion

    @Test
    fun findsTheLostVisitor() {
        val failure = assertFailsWith<Throwable> { countTogether() }
        println(failure.message ?: failure.toString())
        println(failure::class)
    }

    @Test
    fun atomicSeatsNeverSellTwice() = Lincheck.runConcurrentTest {
        val seats = SeatCounter(1)
        val sold = BooleanArray(2)
        val buyers = List(2) { buyer -> thread { sold[buyer] = seats.take() } }
        buyers.forEach { it.join() }
        assertEquals(1, sold.count { it })
    }

    @Test
    fun findsTheUnlinearizableStructure() {
        val failure = assertFailsWith<Throwable> { Lincheck.runConcurrentTest(quiet, PlainSeatsStructure::class) }
        println(failure.message)
    }

    @Test
    fun atomicStructureIsLinearizable() = Lincheck.runConcurrentTest(quiet, AtomicSeatsStructure::class)

    // region publication
    private fun publish(isVolatile: Boolean) = Lincheck.runConcurrentTest(memoryModel = MemoryModel.RelaxedJava) {
        val box = if (isVolatile) SafeBox() else PlainBox()
        var seen = -1
        val writer = thread { box.put(42) }
        val reader = thread { seen = box.take() }
        writer.join()
        reader.join()
        check(seen != 0)
    }
    // endregion

    @Test
    fun relaxedModelFindsTheMissingVolatile() {
        val failure = assertFailsWith<Throwable> { publish(isVolatile = false) }
        println(failure.message ?: failure.toString())
        publish(isVolatile = true)
    }

    @Test
    fun defaultModelMissesIt() = Lincheck.runConcurrentTest {
        val box = PlainBox()
        var seen = -1
        val writer = thread { box.put(42) }
        val reader = thread { seen = box.take() }
        writer.join()
        reader.join()
        check(seen != 0)
    }
}

private val quiet = LincheckSettings {
    modelChecking()
    scenarioGeneration {
        randomScenarios = 20
        invocationsPerScenario = 1_000
        operationsBefore = 1
        operationsPerThread = 2
        operationsAfter = 1
        printExecutionScenarios = false
    }
}

// region plain-seats
class PlainSeats(private var left: Int) {
    fun take(): Boolean {
        if (left == 0) return false
        left--
        return true
    }
}
// endregion

// region structure
class PlainSeatsStructure {
    private val seats = PlainSeats(2)

    @Operation
    fun take() = seats.take()
}
// endregion

class AtomicSeatsStructure {
    private val seats = SeatCounter(2)

    @Operation
    fun take() = seats.take()
}

// region boxes
interface Box {
    fun put(value: Int)

    /** 준비됐으면 값을, 아니면 -1을 준다 */
    fun take(): Int
}

class PlainBox : Box {
    private var value = 0
    private var isReady = false
    override fun put(value: Int) { this.value = value; isReady = true }
    override fun take() = if (isReady) value else -1
}

class SafeBox : Box {
    private var value = 0
    @Volatile private var isReady = false
    override fun put(value: Int) { this.value = value; isReady = true }
    override fun take() = if (isReady) value else -1
}
// endregion

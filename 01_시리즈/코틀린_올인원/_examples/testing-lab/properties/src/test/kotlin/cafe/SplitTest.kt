package cafe

import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SplitTest {
    // region example
    @Test
    fun tenThousandForTwo() = assertEquals(listOf(5_000, 5_000), splitFirstTry(10_000, 2))
    // endregion

    // region property
    @Test
    fun nothingIsLost() = runTest {
        checkAll(Arb.int(0..100_000), Arb.int(1..10)) { total, people ->
            val shares = split(total, people)

            assertEquals(total, shares.sum())
            assertTrue(shares.max() - shares.min() <= 1)
        }
    }
    // endregion

    // region first-try-fails
    @OptIn(ExperimentalKotest::class)
    @Test
    fun firstTryLosesOneWon() = runTest {
        val failure = assertFailsWith<AssertionError> {
            checkAll(PropTestConfig(seed = 5555928559656643802), Arb.int(0..100_000), Arb.int(1..10)) { total, people ->
                assertEquals(total, splitFirstTry(total, people).sum())
            }
        }
        assertContains(failure.message!!, "Arg 0: 1 (shrunk from 11497)")
        assertContains(failure.message!!, "Arg 1: 2 (shrunk from 5)")
    }
    // endregion
}

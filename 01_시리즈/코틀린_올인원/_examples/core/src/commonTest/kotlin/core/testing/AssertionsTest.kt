// kotlin.test의 어설션 (노트 49-02_kotlin.test와_어설션)
package core.testing

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssertionsTest {
    // region equals
    @Test
    fun dataClassesCompareAtOnce() {
        assertEquals(ParsedScore.Valid("다온", 90), parseScore("다온: 90"))
    }

    @Test
    fun decimalsNeedTolerance() {
        assertEquals(0.3, averageScore(listOf(1, 2)) / 5, absoluteTolerance = 1e-9)
        assertEquals(0.3, 0.1 + 0.2, absoluteTolerance = 1e-9)
    }
    // endregion

    // region narrowing
    @Test
    fun assertionsNarrowTypes() {
        val parsed = parseScore("다온: 구십")
        assertIs<ParsedScore.Invalid>(parsed)
        assertContains(parsed.reason, "구십")

        val best = bestName(listOf(ParsedScore.Valid("다온", 90), ParsedScore.Valid("가람", 95)))
        assertNotNull(best)
        assertTrue(best.startsWith("가"))
        assertNull(bestName(emptyList()))
    }
    // endregion

    // region fails
    @Test
    fun emptyScoresFail() {
        val error = assertFailsWith<IllegalArgumentException> { averageScore(emptyList()) }
        assertEquals("점수가 없어요", error.message)
    }
    // endregion

    // region arrays
    @Test
    fun arraysCompareByContent() {
        assertContentEquals(intArrayOf(1, 2), intArrayOf(1, 2))
    }
    // endregion

    // region table
    @Test
    fun manyBrokenLines() {
        val cases = mapOf(
            "다온" to "칸이 1개예요",
            "다온: 90: 하나 더" to "칸이 3개예요",
            "다온: 구십" to "숫자가 아니에요: 구십",
        )
        for ((line, reason) in cases) {
            assertEquals(ParsedScore.Invalid(reason), parseScore(line), "입력: $line")
        }
    }
    // endregion
}

// region lifecycle
class LifecycleTest {
    private val log = mutableListOf<String>()

    @BeforeTest
    fun open() {
        log += "준비"
    }

    @Test
    fun first() {
        log += "첫째"
        assertEquals(listOf("준비", "첫째"), log)
    }

    @Test
    fun second() {
        log += "둘째"
        assertEquals(listOf("준비", "둘째"), log)
    }

    @Ignore
    @Test
    fun notYet() {
        assertTrue(false)
    }

    @AfterTest
    fun close() {
        log.clear()
    }
}
// endregion

class FailureMessagesTest {
    // region message
    @Test
    fun messageComesFirst() {
        val error = assertFailsWith<AssertionError> { assertEquals(3, 4, "합계") }
        assertContains(error.message.orEmpty(), "합계")
    }
    // endregion
}

package core.intro.env

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlaygroundFirstTest {
    @Test
    fun countsMonthsUntilGoal() {
        assertEquals(4, monthsToGoal(goal = 1_000_000, monthly = 300_000))
        assertEquals(1, monthsToGoal(goal = 1, monthly = 300_000))
        assertEquals(0, monthsToGoal(goal = 0, monthly = 300_000))
    }

    @Test
    fun checkedVersionRejectsZero() {
        val error = assertFailsWith<IllegalArgumentException> { monthsToGoalChecked(1_000_000, 0) }
        assertEquals("매달 모으는 금액은 0보다 커야 해요: 0", error.message)
        assertEquals(4, monthsToGoalChecked(1_000_000, 300_000))
    }
}

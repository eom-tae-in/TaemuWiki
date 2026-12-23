package exercise.basics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BasicSyntaxTest {
    @Test
    fun splitsTheBill() {
        assertEquals("1인당 3333원, 남은 1원", splitBill(10_000, 3))
        assertEquals("1인당 5000원", splitBill(10_000, 2))
        assertEquals("1인당 0원, 남은 2원", splitBill(2, 3))
    }

    @Test
    fun findsTheFirstPasswordProblem() {
        assertEquals("공백은 쓸 수 없어요", passwordProblem("a b"))
        assertEquals("8자 이상이어야 해요", passwordProblem("abc123"))
        assertEquals("숫자가 있어야 해요", passwordProblem("abcdefgh"))
        assertEquals("좋아요", passwordProblem("kotlin24"))
    }

    @Test
    fun playsTheClapGame() {
        val expected = listOf("1", "2", "짝", "4", "쿵", "짝", "7", "8", "짝", "쿵", "11", "짝", "13", "14", "짝쿵")
        assertEquals(expected, clapGame(15))
        assertEquals(emptyList(), clapGame(0))
    }

    @Test
    fun averagesValidScores() {
        assertEquals(85.5, averageScore(listOf("90", "81")))
        assertEquals(90.0, averageScore(listOf("90", "결석", "900", "-1", "끝", "10")))
        assertNull(averageScore(listOf("결석", "끝", "100")))
        assertNull(averageScore(emptyList()))
    }

    @Test
    fun countsStepsToOne() {
        assertEquals(0, stepsToOne(1))
        assertEquals(8, stepsToOne(6))
        assertEquals(247, stepsToOne(113_383)) // 도중에 Int의 범위를 넘는다
    }
}

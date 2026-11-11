// 03-07 오류의 종류와 방어적 프로그래밍 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.programming

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ErrorKindsTest {
    @Test
    fun runtimeErrorsDependOnInput() {
        assertEquals(3, parseCount("3"))
        assertFailsWith<NumberFormatException> { parseCount("셋") }
        assertEquals("c", thirdOf(listOf("a", "b", "c")))
        assertFailsWith<IndexOutOfBoundsException> { thirdOf(listOf("a", "b")) }
    }

    @Test
    fun logicErrorGivesWrongAnswerSilently() {
        assertTrue(isLeapYearBuggy(1900))       // 틀린 답: 1900년은 평년
        assertFalse(isLeapYear(1900))
        assertTrue(isLeapYear(2000))
        assertTrue(isLeapYear(2024))
        assertFalse(isLeapYear(2023))
        // 두 함수가 다른 답을 내는 해(1~2100년 사이): 100, 200, 300, 500, …
        assertEquals(16, (1..2100).count { isLeapYearBuggy(it) != isLeapYear(it) })
    }

    @Test
    fun catchingTurnsExceptionIntoValue() {
        assertEquals(42, parseCountOrZero("42"))
        assertEquals(0, parseCountOrZero("셋"))
    }

    @Test
    fun defensiveChecksFailFastWithReason() {
        assertEquals(7_000, withdraw(10_000, 3_000))
        val notPositive = assertFailsWith<IllegalArgumentException> { withdraw(10_000, 0) }
        assertEquals("출금액은 0보다 커야 해요: 0", notPositive.message)
        val tooMuch = assertFailsWith<IllegalArgumentException> { withdraw(1_000, 3_000) }
        assertEquals("잔액이 부족해요: 잔액 1000, 출금액 3000", tooMuch.message)
    }

    @Test
    fun nullForExpectedFailures() {
        assertEquals(42, parseCountOrNull(" 42 "))
        assertNull(parseCountOrNull("-1"))
        assertNull(parseCountOrNull("abc"))
    }

    @Test
    fun quizAnswers() {
        assertFalse(isLeapYear(2100))                 // 1번
        assertEquals(0, parseCountOrZero("3.5"))      // 3번: "3.5"는 Int로 바꿀 수 없다
    }
}

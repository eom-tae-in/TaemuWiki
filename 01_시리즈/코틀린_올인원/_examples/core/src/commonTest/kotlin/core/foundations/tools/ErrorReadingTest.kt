// 05-04 예제의 공통 동작 검증
package core.foundations.tools

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ErrorReadingTest {
    @Test
    fun goodInputWorks() {
        assertEquals(5_500, totalPrice(listOf("우유,2500", "달걀, 3000")))
    }

    @Test
    fun badPriceFailsDeepInside() {
        assertFailsWith<NumberFormatException> { totalPrice(listOf("우유,2500", "달걀,7천원")) }
    }

    @Test
    fun wrappingKeepsTheCause() {
        val error = assertFailsWith<IllegalStateException> { loadReceipt(7, listOf("달걀,7천원")) }
        assertEquals("주문 7번의 합계를 계산하지 못했어요", error.message)
        assertIs<NumberFormatException>(error.cause)
    }

    @Test
    fun betterMessageNamesTheLine() {
        assertEquals(2_500, parsePriceChecked("우유,2500"))
        val error = assertFailsWith<IllegalArgumentException> { parsePriceChecked("달걀,7천원") }
        assertEquals("가격이 숫자가 아니에요: \"달걀,7천원\"", error.message)
    }

    @Test
    fun documentedContracts() {                                                 // API 문서에 적힌 약속
        assertEquals(1, listOf(1, 2, 3).first())
        assertFailsWith<NoSuchElementException> { emptyList<Int>().first() }
        assertEquals(-42, "-42".toInt())
        assertFailsWith<NumberFormatException> { "3.5".toInt() }
        assertFailsWith<NumberFormatException> { "2147483648".toInt() }          // Int.MAX_VALUE + 1
    }

    @Test
    fun quizAnswers() {
        assertFailsWith<IndexOutOfBoundsException> { parseItem("우유") }          // 2번: 쉼표가 없는 줄
    }
}

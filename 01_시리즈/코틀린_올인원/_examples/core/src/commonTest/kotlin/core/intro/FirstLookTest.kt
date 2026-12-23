// 07-01 예제 검증
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals

class FirstLookTest {
    @Test
    fun describesBooks() {
        assertEquals("어린 왕자(짧은 책) - 여우 이야기", describe(shelf[0]))
        assertEquals("토지 1(긴 책) - 메모 없음", describe(shelf[1]))
    }

    @Test
    fun picksLongBooks() {
        assertEquals(listOf("토지 1", "코스모스"), longBookTitles(shelf))
    }

    @Test
    fun dataClassGivesReadableTextAndEquality() {
        assertEquals("Book(title=토지 1, pages=520, memo=null)", shelf[1].toString())
        assertEquals(Book("토지 1", 520), shelf[1])
    }

    @Test
    fun quizAnswers() {
        assertEquals("데미안(보통 책) - 메모 없음", describe(Book("데미안", 200)))   // 2번: 200은 200보다 작지 않다
        assertEquals(emptyList(), longBookTitles(listOf(Book("데미안", 200))))
    }
}

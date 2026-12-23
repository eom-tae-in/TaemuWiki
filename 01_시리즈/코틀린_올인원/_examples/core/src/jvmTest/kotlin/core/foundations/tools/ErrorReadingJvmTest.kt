// 05-04 노트가 인용한 JVM 스택 트레이스의 순서와 줄 번호 검증
package core.foundations.tools

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ErrorReadingJvmTest {
    /** 이 예제 파일에서 나온 줄만 "함수:줄번호"로 뽑는다 (안쪽 호출부터) */
    private fun Throwable.framesInExample(): List<String> =
        stackTrace.filter { it.fileName == "ErrorReading.kt" }.map { "${it.methodName}:${it.lineNumber}" }

    @Test
    fun stackTraceGoesFromTheFailurePointOutwards() {
        val error = assertFailsWith<NumberFormatException> { totalPrice(listOf("우유,2500", "달걀,7천원")) }
        assertEquals("For input string: \"7천원\"", error.message)
        assertEquals("java.lang.NumberFormatException", error.stackTrace.first().className)   // 맨 위는 자바 라이브러리
        assertEquals(listOf("parsePrice:8", "parseItem:12", "totalPrice:17"), error.framesInExample())
    }

    @Test
    fun causeHasItsOwnTrace() {
        val error = assertFailsWith<IllegalStateException> { loadReceipt(7, listOf("달걀,7천원")) }
        assertEquals(listOf("loadReceipt:27"), error.framesInExample())
        assertEquals("parsePrice:8", error.cause?.framesInExample()?.first())
    }

    @Test
    fun quizAnswers() {
        val error = assertFailsWith<IndexOutOfBoundsException> { parseItem("우유") }
        assertEquals("Index: 1, Size: 1", error.message)
        assertEquals(listOf("parseItem:11"), error.framesInExample())
    }
}

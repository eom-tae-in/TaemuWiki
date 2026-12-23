// 15-05 예제의 Native 동작
package core.generics

import kotlin.test.Test
import kotlin.test.assertEquals

class GenericsNativeTest {
    @Test
    fun explicitCastIsChecked() {
        assertEquals("실행하다가 멈춤", anyBoxMistake())
    }

    @Test
    fun typeNames() {
        assertEquals("kotlin.collections.List<kotlin.String?>", fullTypeOf<List<String?>>())
    }

    @Test
    fun readingPollutedList() {
        val result = runCatching { readFirst(pollutedWords()) }
        assertEquals("ClassCastException", result.exceptionOrNull()?.let { it::class.simpleName } ?: "예외 없음")
    }
}

// 15-05 예제의 JS 동작
package core.generics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GenericsJsTest {
    @Test
    fun explicitCastIsChecked() {
        assertEquals("실행하다가 멈춤", anyBoxMistake())
    }

    @Test
    fun pollutionIsSilent() {
        val length: dynamic = readFirst(pollutedWords())
        assertTrue(length == undefined)
    }

    @Test
    fun typeNames() {
        assertEquals("List<String?>", fullTypeOf<List<String?>>())
    }
}

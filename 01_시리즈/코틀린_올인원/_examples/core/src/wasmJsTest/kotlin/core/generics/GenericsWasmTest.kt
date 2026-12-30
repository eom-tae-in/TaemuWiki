// 15-05 예제의 Wasm 동작
package core.generics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GenericsWasmTest {
    @Test
    fun explicitCastIsChecked() {
        assertEquals("실행하다가 멈춤", anyBoxMistake())
    }

    @Test
    fun typeNames() {
        assertEquals("kotlin.collections.List<kotlin.String?>", fullTypeOf<List<String?>>())
    }

    @Test
    fun pollutedListFailsWhenRead() {
        assertFailsWith<ClassCastException> { readFirst(pollutedWords()) }
    }
}

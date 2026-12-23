package core.generics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GenericsJvmTest {
    @Test
    fun wrongCastFailsAtRuntime() {
        assertEquals("실행하다가 멈춤", anyBoxMistake())
        assertFailsWith<ClassCastException> { forcedHole() }
    }

    @Test
    fun pollutionShowsUpWhenReading() {
        val words = pollutedWords()
        assertEquals("[1, 둘]", words.toString())
        val error = assertFailsWith<ClassCastException> { readFirst(words) }
        assertEquals(true, error.message?.startsWith("class java.lang.Integer cannot be cast to class java.lang.String"))
    }

    @Test
    fun arraysRememberTheirElementType() {
        val words: Array<*> = arrayOf("가")
        assertEquals(listOf(true, false), listOf(words.isArrayOf<String>(), words.isArrayOf<Int>()))
    }

    @Test
    fun typeNames() {
        assertEquals("java.util.List<java.lang.String?> (Kotlin reflection is not available)", fullTypeOf<List<String?>>())
    }

    @Test
    fun unsafeGetFailsAtTheCaller() {
        val store = RawStore(mapOf("age" to 20))
        assertFailsWith<ClassCastException> { store.getUnsafe<String>("age").length }
    }
}

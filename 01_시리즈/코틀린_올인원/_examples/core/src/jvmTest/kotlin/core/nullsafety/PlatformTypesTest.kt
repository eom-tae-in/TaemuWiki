package core.nullsafety

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlatformTypesTest {
    private val missing = "taemuwiki.missing"

    @Test
    fun platformValues() {
        assertFailsWith<NullPointerException> { settingLength(missing) }
        assertEquals("기본값", settingOrDefault(missing))
        val strict = assertFailsWith<NullPointerException> { settingStrict(missing) }
        assertEquals("getProperty(...) must not be null", strict.message)
    }

    @Test
    fun nullHidesInAJavaList() {
        val names = nullInList()
        assertEquals(3, names.size)
        val failure = assertFailsWith<NullPointerException> { lengths(names) }
        assertEquals("lengths", failure.stackTrace.first { "PlatformTypes" in it.className }.methodName)
    }

    @Test
    fun leakingThisShowsNull() {
        assertEquals(listOf("제목: null"), TitleScreen("코틀린").lines)
    }
}

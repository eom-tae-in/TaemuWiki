package core.nullsafety

import kotlin.test.Test
import kotlin.test.assertEquals

class NullSafetyJsTest {
    @Test
    fun leakingThisShowsUndefined() {
        assertEquals(listOf("제목: undefined"), TitleScreen("코틀린").lines)
    }
}

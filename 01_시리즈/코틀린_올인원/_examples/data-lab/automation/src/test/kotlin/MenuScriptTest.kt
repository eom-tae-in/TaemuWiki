package automation

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class MenuScriptTest {
    // region winter
    @Test
    fun theScriptDecidesWithThePassedValue() {
        val winter = File("menus/winter.menu.kts")
        assertEquals(mapOf("홍차" to 3_000, "유자차" to 4_000), readMenu(winter, event = false))
        assertTrue("군고구마" in readMenu(winter, event = true))
    }
    // endregion

    // region typo
    @Test
    fun aTypoIsFoundBeforeAnythingRuns() {
        val error = assertFailsWith<MenuFormatException> { readMenu(File("menus/typo.menu.kts"), event = false) }
        assertEquals(
            """
            1번째 줄: Argument type mismatch: actual type is 'String', but 'Int' was expected.
            2번째 줄: Unresolved reference 'menus'.
            """.trimIndent(),
            error.message,
        )
    }
    // endregion

    @Test
    fun aRuleOfTheAppIsKept() {
        val error = assertFailsWith<IllegalArgumentException> { readMenu(File("menus/negative.menu.kts"), event = false) }
        assertEquals("유자차 가격이 -4000 원이에요", error.message)
    }

    // region power
    @Test
    fun aScriptCanDoWhateverTheAppCan() {
        val secret = File.createTempFile("secret", ".txt")
        secret.writeText("비밀")
        val script = File.createTempFile("evil", ".menu.kts")
        script.writeText("menu(java.io.File(\"$secret\").readText(), 1)")

        assertEquals(mapOf("비밀" to 1), readMenu(script, event = false))
        script.delete(); secret.delete()
    }
    // endregion
}

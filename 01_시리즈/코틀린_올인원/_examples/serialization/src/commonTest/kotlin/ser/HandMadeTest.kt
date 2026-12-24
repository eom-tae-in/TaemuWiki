package ser

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HandMadeTest {
    @Test
    fun valueClassNeedsNothing() {
        assertEquals("""{"menu":"라테","price":5000}""", Json.encodeToString(PriceTag("라테", Won(5000))))
    }

    @Test
    fun colorBecomesText() {
        // region color
        val autumn = Theme("가을", main = Color(255, 140, 0), accents = listOf(Color(0, 0, 0)))
        val text = """{"name":"가을","main":"#ff8c00","accents":["#000000"]}"""

        assertEquals(text, Json.encodeToString(autumn))
        assertEquals(autumn, Json.decodeFromString(text))
        // endregion
        assertFailsWith<IllegalArgumentException> { Json.decodeFromString<Theme>("""{"name":"가을","main":"주황"}""") }
    }

    @Test
    fun surrogate() {
        // region hours
        assertEquals("""{"open":9,"close":18}""", Json.encodeToString(OpenHours("9-18")))
        assertEquals(18, Json.decodeFromString<OpenHours>("""{"open":9,"close":18}""").close)
        assertFailsWith<IllegalArgumentException> { Json.decodeFromString<OpenHours>("""{"open":18,"close":9}""") }
        // endregion
    }

    @Test
    fun oneOrMany() {
        // region one-or-many
        assertEquals(Tagged(listOf("hot")), Json.decodeFromString("""{"tags":"hot"}"""))
        assertEquals(Tagged(listOf("hot", "sweet")), Json.decodeFromString("""{"tags":["hot","sweet"]}"""))
        // endregion
    }
}

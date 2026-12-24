package core.tooling

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LanguageServerTest {
    // region request
    private val request =
        """{"method":"textDocument/rename","params":{"newName":"맛"}}"""
    // endregion

    @Test
    fun lengthCountsBytes() {
        assertEquals(57, request.length)
        assertEquals("Content-Length: 59", frame(request).decodeToString().substringBefore("\r\n"))
        assertEquals(request, unframe(frame(request)))
    }

    @Test
    fun lengthInCharactersCutsTheMessage() {
        val wrong = "Content-Length: ${request.length}\r\n\r\n$request".encodeToByteArray()
        assertNotEquals(request, unframe(wrong))
        assertEquals(request.dropLast(2), unframe(wrong))
    }

    // region rename
    private val source = "fun receipt(guest: Guest, menu: Menu) = guest.name + menu.name"

    @Test
    fun serverAnswersWithEdits() {
        val edits = listOf(TextEdit(line = 0, start = 58, end = 62, newText = "title"))
        assertEquals(
            "fun receipt(guest: Guest, menu: Menu) = guest.name + menu.title",
            applyEdits(source, edits),
        )
    }
    // endregion

    @Test
    fun editsOnOneLineAreAppliedFromTheEnd() {
        val source = "menu.name + menu.price"
        val edits = listOf(TextEdit(0, 0, 4, "drink"), TextEdit(0, 12, 16, "drink"))

        assertEquals("drink.name + drink.price", applyEdits(source, edits))

        val fromTheFront = edits.fold(source) { text, edit -> applyEdits(text, listOf(edit)) }
        assertEquals("drink.name +drinku.price", fromTheFront)
    }

    @Test
    fun columnCountsUtf16Units() {
        assertEquals(2, "🍰".length)
        assertEquals("🍰 = cake", applyEdits("🍰 = menu", listOf(TextEdit(0, 5, 9, "cake"))))
    }
}

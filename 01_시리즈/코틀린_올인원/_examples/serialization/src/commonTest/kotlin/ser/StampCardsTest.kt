package ser

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class StampCardsTest {
    @Test
    fun handMadeLineBreaksOnComma() {
        assertEquals("하나,3", PaperCard("하나", 3).toLine())
        assertEquals(PaperCard("하나", 3), paperCardOf("하나,3"))
        assertFailsWith<NumberFormatException> { paperCardOf(PaperCard("하나, 두리", 3).toLine()) }
    }

    @Test
    fun roundTrip() {
        // region round-trip
        val card = StampCard("하나, 두리", stamps = 3)

        val text = save(card)
        assertEquals("""{"owner":"하나, 두리","stamps":3}""", text)

        val restored = load(text)
        assertEquals(card, restored)
        assertNotSame(card, restored)
        // endregion
    }

    @Test
    fun sharedReferenceBecomesTwoCopies() {
        // region shared
        val hana = Guest("하나")
        val before = Table(host = hana, payer = hana)
        val after = Json.decodeFromString<Table>(Json.encodeToString(before))

        assertSame(before.host, before.payer)
        assertNotSame(after.host, after.payer)
        assertEquals(before, after)
        // endregion
    }
}

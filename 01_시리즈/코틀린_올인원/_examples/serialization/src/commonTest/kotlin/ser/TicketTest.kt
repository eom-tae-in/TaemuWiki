package ser

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private var seatsHandedOut = 0

private fun nextSeat(): Int = ++seatsHandedOut

@Serializable
private data class Seat(val row: Int = 1, val number: Int = nextSeat())

class TicketTest {
    @Test
    fun defaultExpressionRunsOnlyWhenMissing() {
        val before = seatsHandedOut
        assertEquals(Seat(row = 1, number = 5), Json.decodeFromString("""{"number":5}"""))
        assertEquals(before, seatsHandedOut)

        val seat = Json.decodeFromString<Seat>("""{"row":2}""")
        assertEquals(before + 1, seatsHandedOut)

        Json.encodeToString(seat)
        assertEquals(before + 2, seatsHandedOut)
    }

    @Test
    fun descriptorKnowsShape() {
        // region descriptor
        val shape = Ticket.serializer().descriptor

        assertEquals("ser.Ticket", shape.serialName)
        assertEquals(listOf("movie", "seats"), shape.elementNames.toList())
        assertEquals(listOf(false, true), List(shape.elementsCount) { shape.isElementOptional(it) })
        // endregion
    }

    @Test
    fun handMadeDoesTheSame() {
        // region by-hand
        for (ticket in listOf(Ticket("별밤"), Ticket("별밤", seats = 3))) {
            val generated = Json.encodeToString(Ticket.serializer(), ticket)

            assertEquals(generated, Json.encodeToString(TicketByHand, ticket))
            assertEquals(ticket, Json.decodeFromString(TicketByHand, generated))
        }
        // endregion
        assertFailsWith<SerializationException> { Json.decodeFromString(TicketByHand, "{}") }
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun messageCarriesInput() {
        // region leak
        val secret = """{"movie":"별밤","phone":"010-0000-0000"}"""
        val quietJson = Json { exceptionsWithDebugInfo = false }

        val loud = assertFailsWith<SerializationException> { Json.decodeFromString<Ticket>(secret) }
        val quiet = assertFailsWith<SerializationException> { quietJson.decodeFromString<Ticket>(secret) }

        assertTrue("010-0000-0000" in loud.message!!)
        assertFalse("010-0000-0000" in quiet.message!!)
        // endregion
    }

    @Test
    fun tooDeepIsRejected() {
        // region deep
        fun rooms(depth: Int) = """{"inner":""".repeat(depth) + "null" + "}".repeat(depth)

        Json.decodeFromString<Room>(rooms(400))
        assertFailsWith<SerializationException> { Json.decodeFromString<Room>(rooms(401)) }
        // endregion
    }
}

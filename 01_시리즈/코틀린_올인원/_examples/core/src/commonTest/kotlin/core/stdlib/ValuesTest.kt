package core.stdlib

import kotlin.io.encoding.Base64
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

class ValuesTest {
    private val people = listOf("하나", "두리", "세나", "네오", "다온")

    @Test
    fun theSameSeedDrawsTheSameWinners() {
        assertEquals(drawWinners(people, 2, Random(3)), drawWinners(people, 2, Random(3)))
        assertEquals(2, drawWinners(people, 2).toSet().size)
        repeat(100) { assertTrue(Random.nextInt(6) in 0..5) }
    }

    @Test
    fun laterIdsAreBigger() {
        val cards = List(100) { OrderCard("라테") }
        assertEquals(cards, cards.sortedBy { it.id })
        assertEquals(cards[3], findCard(cards, cards[3].id.toHexString()))
        assertNull(findCard(cards, "라테"))
        assertNull(findCard(cards, Uuid.random().toString()))
    }

    @Test
    fun modNeverGoesBelowZero() {
        assertEquals(4, seatAfter(seat = 1, move = -2, seats = 5))
        assertEquals(-1, (1 - 2) % 5)
    }

    @Test
    fun halvesRoundInTwoWays() {
        assertEquals(3, 2.5.roundToInt())
        assertEquals(2.0, round(2.5))
        assertEquals(-2, (-2.5).roundToInt())
        assertEquals(4_500, discounted(5_000, 10))
        assertEquals(Int.MIN_VALUE, abs(Int.MIN_VALUE))
    }

    @Test
    fun textSurvivesTheTrip() {
        val note = "창가 자리? 네~"
        assertEquals(note, fromQrText(toQrText(note)))
        assertEquals("+/+/", Base64.encode(byteArrayOf(-5, -1, -65)))
        assertEquals("-_-_", Base64.UrlSafe.encode(byteArrayOf(-5, -1, -65)))
        assertFailsWith<IllegalArgumentException> { Base64.decode("-_-_") }
        assertEquals("#ff8c00", colorCode(255, 140, 0))
    }
}

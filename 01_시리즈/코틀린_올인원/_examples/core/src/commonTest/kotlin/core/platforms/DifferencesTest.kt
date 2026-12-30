package core.platforms

import kotlin.test.Test
import kotlin.test.assertEquals

class DifferencesTest {
    @Test
    fun sameEverywhere() {
        assertEquals("범위 밖", fromList(listOf(1, 2), 5))
        assertEquals("Ticket", nameOf(Ticket()))
        assertEquals("5000원", wonText(5_000.0))
        assertEquals(null, shareOrNull(10, 0))
        assertEquals(3, shareOrNull(10, 3))
        assertEquals(2, "😀".length)
        assertEquals(null, intArrayOf(1, 2).getOrNull(5))
    }

    @Test
    fun printsWhatThisPlatformDoes() {
        println(
            "차이: ${priceText(5.0)} | ${priceText(1e10)} | ${rateText(0.1f)} | 1은 Double? ${isFraction(1)} | 1.0은 Int? ${isWhole(1.0)}" +
                " | 배열 ${fromArray(intArrayOf(1, 2), 5)} | ${looksOf(Ticket())} | ${looksOf(Any())}",
        )
    }
}

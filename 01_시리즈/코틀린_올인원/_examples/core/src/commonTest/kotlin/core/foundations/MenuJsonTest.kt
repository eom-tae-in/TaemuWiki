package core.foundations

import kotlin.test.Test
import kotlin.test.assertEquals

class MenuJsonTest {
    private val latte = Dish("라테", 5_000, listOf("따뜻", "우유"), soldOut = false)

    @Test
    fun oneDishInTwoFormats() {
        assertEquals("라테,5000,따뜻 우유,false", latte.toCsv())
        assertEquals("""{"name": "라테", "price": 5000, "tags": ["따뜻", "우유"], "soldOut": false}""", latte.toJson())
    }

    @Test
    fun aCommaInTheNameAddsAColumn() =
        assertEquals(5, latte.copy(name = "라테, 큰 컵").toCsv().split(',').size)

    @Test
    fun quotesAreEscaped() {
        assertEquals("""{"name": ""오늘의" 라테"}""", naiveJson("\"오늘의\" 라테"))
        assertEquals(""""\"오늘의\" 라테"""", jsonText("\"오늘의\" 라테"))
        assertEquals(""""한 줄\n두 줄\u0009끝"""", jsonText("한 줄\n두 줄\t끝"))
    }
}

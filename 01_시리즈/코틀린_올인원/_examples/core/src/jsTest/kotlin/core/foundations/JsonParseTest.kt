package core.foundations

import kotlin.js.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class JsonParseTest {
    @Test
    fun aRealParserReadsOurText() {
        val dish = JSON.parse<Json>(Dish("\"오늘의\" 라테", 5_000, listOf("우유"), soldOut = true).toJson())
        assertEquals("\"오늘의\" 라테", dish["name"])
        assertEquals(5_000, dish["price"])
        assertEquals(true, dish["soldOut"])
    }

    @Test
    fun aRealParserRejectsTheNaiveText() {
        assertFails { JSON.parse<Json>(naiveJson("\"오늘의\" 라테")) }
        assertFails { JSON.parse<Json>("""{"name": "라테",}""") }
        assertFails { JSON.parse<Json>("""{"name": "라테"} // 메모""") }
        assertFails { JSON.parse<Json>("""{'name': '라테'}""") }
    }

    // region big
    @Test
    fun aBigNumberChangesQuietly() {
        val order = JSON.parse<Json>("""{"id": 9007199254740993, "idText": "9007199254740993"}""")
        assertEquals("9007199254740992", order["id"].toString())
        assertEquals("9007199254740993", order["idText"])
    }
    // endregion

    @Test
    fun theLastOfTheSameNamesWins() =
        assertEquals(2, JSON.parse<Json>("""{"price": 1, "price": 2}""")["price"])
}

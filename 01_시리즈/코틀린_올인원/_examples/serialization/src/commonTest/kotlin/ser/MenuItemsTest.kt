package ser

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MenuItemsTest {
    @Test
    fun defaultsAreLeftOut() {
        // region defaults
        val latte = MenuItem("라테", 5000, selected = true)

        assertEquals("""{"menu_name":"라테","price":5000}""", Json.encodeToString(latte))
        assertEquals(latte.copy(selected = false), Json.decodeFromString("""{"menu_name":"라테","price":5000}"""))
        // endregion
    }

    @Test
    fun newKeysFromServer() {
        // region new-server
        val fromNewServer = """{"menu_name":"라테","price":5000,"calories":180,"size":"EXTRA"}"""

        assertFailsWith<SerializationException> { Json.decodeFromString<MenuItem>(fromNewServer) }
        assertEquals(MenuItem("라테", 5000), jsonFromOthers.decodeFromString(fromNewServer))
        // endregion
    }

    @Test
    fun forPeople() {
        assertEquals(
            """
            {
                "menu_name": "라테",
                "price": 5000,
                "size": "REGULAR"
            }
            """.trimIndent(),
            jsonForPeople.encodeToString(MenuItem("라테", 5000)),
        )
    }

    @Test
    fun nullableIsNotOptional() {
        // region nullable
        assertFailsWith<SerializationException> { orderOf("""{"number": 7, "items": []}""") }
        assertEquals(null, orderOf("""{"number": 7, "items": [], "memo": null}""").memo)
        // endregion
        val noNulls = Json { explicitNulls = false }
        assertEquals(null, noNulls.decodeFromString<Order>("""{"number":7,"items":[]}""").memo)
    }

    @Test
    fun coercingFixesOnlyTwoThings() {
        assertEquals(CupSize.REGULAR, jsonFromOthers.decodeFromString<MenuItem>("""{"menu_name":"라테","price":1,"size":null}""").size)
        assertFailsWith<SerializationException> {
            jsonFromOthers.decodeFromString<MenuItem>("""{"menu_name":"라테","price":"오천 원"}""")
        }
        assertEquals("""{"number":7,"items":[]}""", Json { explicitNulls = false }.encodeToString(Order(7, emptyList(), null)))
    }

    @Test
    fun snakeCase() {
        assertEquals("""{"staff_name":"하나","start_hour":9}""", snakeCaseJson.encodeToString(Shift("하나", 9)))
    }

    @Test
    fun oldNamesStillRead() {
        // region renamed
        assertEquals(Member("하나"), Json.decodeFromString("""{"title":"하나"}"""))
        assertEquals("""{"name":"하나"}""", Json.encodeToString(Member("하나")))
        // endregion
    }

    @Test
    fun versionIsAlwaysWritten() {
        assertEquals("""{"owner":"하나","version":2}""", Json.encodeToString(Backup("하나")))
    }
}

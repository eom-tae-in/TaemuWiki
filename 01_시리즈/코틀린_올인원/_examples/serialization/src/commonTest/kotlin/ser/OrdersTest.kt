package ser

import kotlinx.serialization.MissingFieldException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class OrdersTest {
    @Test
    fun nestedTypes() {
        // region nested
        val order = Order(7, listOf(OrderItem("라테", 2)), memo = null)

        assertEquals("""{"number":7,"items":[{"menu":"라테","count":2}],"memo":null}""", order.toJson())
        assertEquals(order, orderOf(order.toJson()))
        // endregion
    }

    @Test
    fun collectionsWork() {
        // region collections
        val today = listOf(OrderItem("라테", 1), OrderItem("쿠키", 3))
        val text = Json.encodeToString(today)

        assertEquals(today, Json.decodeFromString<List<OrderItem>>(text))
        assertEquals("""{"라테":5000}""", Json.encodeToString(mapOf("라테" to 5000)))
        // endregion
    }

    @Test
    fun failures() {
        // region failures
        assertFailsWith<MissingFieldException> { orderOf("""{"number": 7}""") }
        assertFailsWith<SerializationException> { orderOf("""{"number": "일곱", "items": [], "memo": null}""") }
        assertFailsWith<SerializationException> { orderOf("""{"number": 7""") }
        // endregion
        assertFailsWith<SerializationException> { orderOf("""{"number":7,"items":[],"memo":null,"color":"red"}""") }
    }

    @Test
    fun messageHasPath() {
        val problem = assertFailsWith<SerializationException> {
            orderOf("""{"number":7,"items":[{"menu":"라테","count":"둘"}],"memo":null}""")
        }
        assertContains(problem.message!!, "\$.items[0].count")
    }

    @Test
    fun initRunsWhileDecoding() {
        // region init
        val noCount = """{"number": 7, "items": [{"menu": "라테", "count": 0}], "memo": null}"""

        val problem = assertFailsWith<IllegalArgumentException> { orderOf(noCount) }
        assertEquals("수량은 1부터예요: 0", problem.message)
        // endregion
        assertEquals(Received.Rejected, receive(noCount))
        assertEquals(Received.Rejected, receive("주문이요!"))
        assertIs<Received.Accepted>(receive("""{"number":7,"items":[],"memo":"덜 달게"}"""))
    }
}

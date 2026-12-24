package ser

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OrderFilesTest {
    @Test
    fun ordersSurviveInFile() {
        val file = createTempFile("orders", ".json")
        val orders = listOf(Order(7, listOf(OrderItem("라테", 2)), "덜 달게"))
        saveOrders(file, orders)
        assertEquals(orders, loadOrders(file))
        file.deleteIfExists()
    }

    @Test
    fun plainClassFailsAtRuntime() {
        // region plain
        class Visitor(val name: String)

        assertFailsWith<SerializationException> { Json.encodeToString(Visitor("하나")) }
        // endregion
    }
}

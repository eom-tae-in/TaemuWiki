package orders

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OrderViewTest {
    private val latte = OrderView(7_123_456_789_012_345_677, "라떼")
    private val safeLatte = SafeOrderView(latte.id, latte.menu)

    /** 서버가 먼저 글자로 바꿔도 옛 코틀린 앱은 읽는다. 거꾸로는 안 된다 */
    @Test
    fun oldReaderReadsNewText() {
        assertEquals(listOf(latte), Json.decodeFromString<List<OrderView>>(safeOrderListJson(listOf(safeLatte))))
        assertFailsWith<SerializationException> {
            Json.decodeFromString<List<SafeOrderView>>(orderListJson(listOf(latte)))
        }
    }
}

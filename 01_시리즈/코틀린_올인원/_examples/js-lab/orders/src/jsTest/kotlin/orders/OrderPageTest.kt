package orders

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromDynamic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class OrderPageTest {
    private val id = 7_123_456_789_012_345_677

    // region neighbours
    @Test
    fun neighboursBecomeTheSameOrder() {
        val json = orderListJson(listOf(OrderView(id, "라떼"), OrderView(id + 1, "모카")))
        val (latte, mocha) = cancelUrls(json)
        assertEquals(latte, mocha)
        assertNotEquals("/orders/$id/cancel", latte)
    }
    // endregion

    // region round-trip
    @Test
    fun textSurvivesTheBrowser() {
        val orders = listOf(id, Long.MAX_VALUE).map { SafeOrderView(it, "라떼") }
        val expected = orders.map { "/orders/${it.id}/cancel" }
        assertEquals(expected, safeCancelUrls(safeOrderListJson(orders)))
    }
    // endregion

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun kotlinReaderIsExactOrRefuses() {
        val json = orderListJson(listOf(OrderView(id, "라떼")))
        assertEquals(listOf("/orders/$id/cancel"), cancelUrlsByKotlin(json))
        assertFailsWith<SerializationException> { Json.decodeFromDynamic<List<OrderView>>(JSON.parse(json)) }
    }
}

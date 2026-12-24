package tour

import org.jetbrains.kotlinx.dataframe.api.rows
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class OfficialTourTest {
    @Test
    fun tableAddsUpByMenu() {
        val totals = totalsByMenu().rows().map { it["menu"] to it["total"] }
        assertEquals(listOf<Pair<Any?, Any?>>("라떼" to 15000, "식혜" to 4000), totals)
    }

    @Test
    fun callTravelsAsText() {
        val result = callOverWire()
        // region message
        assertEquals(5000, result.price)
        assertEquals(listOf("라떼", "식혜"), result.orders)
        val request = result.messages.first { "price" in it }
        assertContains(request, """"data":"{\"menu\":\"라떼\"}"""")
        // endregion
    }
}

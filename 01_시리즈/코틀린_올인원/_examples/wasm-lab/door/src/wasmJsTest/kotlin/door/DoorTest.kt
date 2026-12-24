@file:OptIn(ExperimentalWasmJsInterop::class)

package door

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

private fun orderNumber(): Long = js("9007199254740993n")
private fun textAsInt(): Int = js("'5'")
private fun nothing(): JsAny = js("undefined")

class DoorTest {
    @Test
    fun callsJavaScript() = runTest {
        assertEquals("4,500원", wonText(4_500))
        assertEquals("라떼...... 원", narrowReceipt("라떼"))
        assertEquals(3, stockOf("라떼"))
    }

    @Test
    fun javaScriptErrorsAreJsExceptions() {
        assertEquals(5_000, priceIn("""{ "price": 5000 }"""))
        assertEquals(null, priceIn("메뉴판"))
        val failure = assertFailsWith<JsException> { wonTextOfNothing() }
        assertTrue((failure as Throwable) !is Exception)
    }

    @Test
    fun valuesAreShapedAtTheDoor() {
        assertEquals(9_007_199_254_740_993, orderNumber())
        assertEquals(6, textAsInt() + 1)
        assertFailsWith<NullPointerException> { nothing() }
    }

    @Test
    fun exportsWorkOnReferences() {
        val cart = newCart()
        addTo(cart, price = 5_000, count = 3)
        assertEquals(15_000, totalOf(cart))
        assertEquals("모카", menuNames()[1].toString())
    }
}

private fun wonTextOfNothing(): String = js("(null).toLocaleString()")

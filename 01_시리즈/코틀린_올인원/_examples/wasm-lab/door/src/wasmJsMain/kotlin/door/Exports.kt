@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalJsExport::class)

package door

// region cart
class Cart {
    private val prices = mutableListOf<Int>()
    fun add(price: Int, count: Int) { repeat(count) { prices += price } }
    val total: Int get() = prices.sum()
}
// endregion

// region export
/** 클래스는 못 내보낸다. 번호표(JsReference)와 함수만 내보낸다 */
@JsExport
fun newCart(): JsReference<Cart> = Cart().toJsReference()

@JsExport
fun addTo(cart: JsReference<Cart>, price: Int, count: Int) {
    cart.get().add(price, count)
}

@JsExport
fun totalOf(cart: JsReference<Cart>): Int = cart.get().total
// endregion

// region list
@JsExport
fun menuNames(): JsArray<JsString> =
    listOf("라떼", "모카").map { it.toJsString() }.toJsArray()
// endregion

// region odd
/** 자바스크립트가 아무것이나 넣어도 여기서는 이미 Int다 */
@JsExport
fun half(price: Int): Int = price / 2

@JsExport
fun hello(name: String): String = "$name 님, 어서 오세요"
// endregion

fun main() {}

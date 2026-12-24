@file:JsModule("receipt-printer")

package kiosk.printer

// region declarations
external interface ReceiptOptions {
    var width: Int?
    var currency: String?
}

external fun printReceipt(
    title: String,
    options: ReceiptOptions = definedExternally,
): String

external class Drawer(owner: String) {
    val total: Int
    fun put(coin: Int): Int

    companion object {
        val count: Int
    }
}
// endregion

external val tips: dynamic

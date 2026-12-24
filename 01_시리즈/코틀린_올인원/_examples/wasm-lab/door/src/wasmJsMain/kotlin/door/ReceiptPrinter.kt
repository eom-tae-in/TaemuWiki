@file:JsModule("receipt-printer")
@file:OptIn(ExperimentalWasmJsInterop::class)

package door.printer

// region declarations
external interface ReceiptOptions : JsAny {
    var width: Int?
    var currency: String?
}

external fun printReceipt(
    title: String,
    options: ReceiptOptions = definedExternally,
): String
// endregion

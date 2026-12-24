@file:OptIn(ExperimentalWasmJsInterop::class)

package door

import door.printer.ReceiptOptions
import door.printer.printReceipt
import kotlin.js.Promise
import kotlinx.coroutines.await

// region snippet
/** 자바스크립트 한 줄. 최상위 함수의 몸통 전체여야 한다 */
fun wonText(price: Int): String =
    js("price.toLocaleString('ko-KR') + '원'")

private fun emptyOptions(): ReceiptOptions = js("({})")
// endregion

// region options
fun narrowReceipt(title: String): String =
    printReceipt(title, emptyOptions().apply { width = 8 })
// endregion

// region promise
/** 자바스크립트 쪽 함수라고 하자. 숫자는 JsNumber로 받는다 */
private fun askStock(name: String): Promise<JsNumber> =
    js("Promise.resolve(name === '라떼' ? 3 : 0)")

suspend fun stockOf(name: String): Int =
    askStock(name).await<JsNumber>().toInt()
// endregion

// region failure
private fun readPrice(json: String): Int = js("JSON.parse(json).price")

/** 자바스크립트가 던진 것은 JsException으로 온다. Exception은 아니다 */
fun priceIn(json: String): Int? =
    try { readPrice(json) } catch (failure: JsException) { null }
// endregion

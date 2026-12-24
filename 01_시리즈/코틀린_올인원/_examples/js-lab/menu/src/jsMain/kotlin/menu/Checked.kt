@file:OptIn(ExperimentalJsExport::class)

package menu

// region checked
/** 자바스크립트에서 온 값은 타입을 믿을 수 없다. 들어오는 문에서 확인한다 */
@JsExport
fun priceFrom(raw: dynamic): Int {
    require(jsTypeOf(raw) == "number") {
        "가격은 숫자여야 해요: ${JSON.stringify(raw)}"
    }
    return raw.unsafeCast<Double>().toInt()
}
// endregion

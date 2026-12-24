package orders

import kotlinx.serialization.json.Json

// region page
/** JSON.parse로 읽은 주문. 컴파일러는 이 타입을 그대로 믿는다 */
external interface ParsedOrder {
    val id: Double
    val menu: String
}

fun cancelUrls(json: String): List<String> =
    JSON.parse<Array<ParsedOrder>>(json).map { "/orders/${it.id}/cancel" }
// endregion

// region safe-page
external interface ParsedSafeOrder {
    val id: String
    val menu: String
}

fun safeCancelUrls(json: String): List<String> =
    JSON.parse<Array<ParsedSafeOrder>>(json).map { "/orders/${it.id}/cancel" }
// endregion

// region kotlin-reader
/** 글을 코틀린 라이브러리로 바로 읽는다. JSON.parse를 거치지 않는다 */
fun cancelUrlsByKotlin(json: String): List<String> =
    Json.decodeFromString<List<OrderView>>(json)
        .map { "/orders/${it.id}/cancel" }
// endregion

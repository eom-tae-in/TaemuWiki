// 노트: 62-15. 서버의 Long이 브라우저를 지나며 끝자리가 바뀐다.
package orders

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.LongAsStringSerializer
import kotlinx.serialization.json.Json

// region before
@Serializable
data class OrderView(val id: Long, val menu: String)

/** 서버가 화면에 보내는 글 */
fun orderListJson(orders: List<OrderView>): String =
    Json.encodeToString(orders)
// endregion

// region after
@Serializable
data class SafeOrderView(
    @Serializable(with = LongAsStringSerializer::class) val id: Long,
    val menu: String,
)

fun safeOrderListJson(orders: List<SafeOrderView>): String =
    Json.encodeToString(orders)
// endregion

// 노트: 36-99_직렬화_복습
package ser

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

// region note
@Serializable
data class DeliveryNote(
    @SerialName("order_no") val number: Int,
    val address: String,
    val payment: Payment,
    @SerialName("ordered_at") val orderedAt: Instant,
    val memo: String = "",
)
// endregion

// region delivery
data class Delivery(val number: Int, val address: String, val prepaid: Boolean, val memo: String)

private val fromPartner = Json { ignoreUnknownKeys = true }

fun deliveryFrom(text: String): Result<Delivery> = runCatching {
    val note = fromPartner.decodeFromString<DeliveryNote>(text)
    require(note.address.isNotBlank()) { "주소가 비었어요" }
    Delivery(note.number, note.address.trim(), prepaid = note.payment is CardPayment, note.memo)
}
// endregion

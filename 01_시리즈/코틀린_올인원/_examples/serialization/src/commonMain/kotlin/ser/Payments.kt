// 노트: 36-04_다형성_직렬화
package ser

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

// region payment
@Serializable
sealed interface Payment

@Serializable
@SerialName("card")
data class CardPayment(val amount: Int, val last4: String) : Payment

@Serializable
@SerialName("cash")
data class CashPayment(val amount: Int) : Payment

@Serializable
@SerialName("free")
data object FreePayment : Payment
// endregion

// region coupon
interface Coupon

@Serializable
@SerialName("rate")
data class RateCoupon(val percent: Int) : Coupon

@Serializable
@SerialName("unknown")
data class UnknownCoupon(val type: String) : Coupon

@Serializable
data class Wallet(val coupons: List<Coupon>)
// endregion

// region module
val couponModule = SerializersModule {
    polymorphic(Coupon::class) {
        subclass(RateCoupon::class)
        defaultDeserializer { UnknownCoupon.serializer() }
    }
}

val couponJson = Json {
    serializersModule = couponModule
    ignoreUnknownKeys = true
}
// endregion

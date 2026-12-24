// 노트: 62-16. 플러그인을 켠 앱이, 켜지 않은 모듈의 클래스를 JSON으로 바꾼다.
package cases

import coupon.Coupon
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// region api
@Serializable
data class Receipt(val id: Int, val menu: String)

fun receiptJson(receipt: Receipt): String = Json.encodeToString(receipt)

fun couponJson(coupon: Coupon): String = Json.encodeToString(coupon)
// endregion

fun couponListJson(coupons: List<Coupon>): String = Json.encodeToString(coupons)

fun fixedCouponJson(coupon: coupon.fixed.Coupon): String = Json.encodeToString(coupon)

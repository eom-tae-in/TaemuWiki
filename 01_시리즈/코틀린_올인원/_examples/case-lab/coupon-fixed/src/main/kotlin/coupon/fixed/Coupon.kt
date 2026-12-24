// 노트: 62-16. 글자 하나 다르지 않은 클래스. 다른 것은 빌드 파일뿐이다.
package coupon.fixed

import kotlinx.serialization.Serializable

@Serializable
data class Coupon(val code: String, val percent: Int)

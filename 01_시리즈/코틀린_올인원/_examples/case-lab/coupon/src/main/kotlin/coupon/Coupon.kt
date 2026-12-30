// 노트: 62-16. 이 모듈의 빌드 파일에는 직렬화 플러그인이 빠져 있다.
package coupon

import kotlinx.serialization.Serializable

// region coupon
@Serializable
data class Coupon(val code: String, val percent: Int)
// endregion

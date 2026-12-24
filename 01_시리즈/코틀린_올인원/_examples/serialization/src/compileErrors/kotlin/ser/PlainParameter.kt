// 노트: 36-05_KSerializer로_직렬화기_만들기 — 생성자에 프로퍼티가 아닌 매개변수가 있으면 만들어 주지 않는다
package ser.errors

import kotlinx.serialization.Serializable

// region parameter
@Serializable // ❌ 컴파일 오류(PRIMARY_CONSTRUCTOR_PARAMETER_IS_NOT_A_PROPERTY)
class Hours(text: String) {
    val open: Int = text.substringBefore("-").toInt()
    val close: Int = text.substringAfter("-").toInt()
}
// endregion

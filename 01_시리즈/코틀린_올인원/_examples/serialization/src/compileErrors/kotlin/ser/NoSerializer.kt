// 노트: 36-02_kotlinx.serialization_기초 — 안에 든 타입도 준비돼야 한다
package ser.errors

import kotlinx.serialization.Serializable

// region nested
class Address(val street: String)

@Serializable
class Delivery(val menu: String, val to: Address) // ❌ 컴파일 오류(SERIALIZER_NOT_FOUND)
// endregion

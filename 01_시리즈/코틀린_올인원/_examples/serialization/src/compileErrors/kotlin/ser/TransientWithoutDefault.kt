// 노트: 36-03_직렬화_세부_설정 — 읽을 때 채울 값이 없다
package ser.errors

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

// region transient
@Serializable
class Panel(val title: String, @Transient val cache: String) // ❌ 컴파일 오류(TRANSIENT_MISSING_INITIALIZER)
// endregion

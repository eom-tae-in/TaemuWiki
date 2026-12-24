// 노트: 35-05_API_레퍼런스의_버전·플랫폼_표기
package core.stdlib

import kotlin.time.Instant
import kotlin.uuid.Uuid

// region v7
val now = Uuid.generateV7()
val past = Uuid.generateV7NonMonotonicAt(Instant.parse("2026-01-01T00:00:00Z")) // ❌ 컴파일 오류(OPT_IN_USAGE_ERROR)
// endregion

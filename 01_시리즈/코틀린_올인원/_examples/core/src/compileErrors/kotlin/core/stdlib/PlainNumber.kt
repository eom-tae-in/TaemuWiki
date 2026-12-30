// 노트: 35-02_kotlin.time과_Duration
package core.stdlib

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

fun remind(after: Duration): String = "$after 뒤에 알려 드려요"

// region plain
val fine = remind(5.minutes)
val unclear = remind(5) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
// endregion

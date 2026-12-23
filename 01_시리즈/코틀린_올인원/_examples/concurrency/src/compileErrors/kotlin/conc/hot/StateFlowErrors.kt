// 컴파일되지 않아야 하는 예제. 노트: 30-02_StateFlow
package conc.hot.errors

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// region read-only
class Scoreboard {
    private val _score = MutableStateFlow(0)
    val score: StateFlow<Int> = _score.asStateFlow()
}

fun cheat(board: Scoreboard) {
    board.score.value = 99 // ❌ 컴파일 오류(VAL_REASSIGNMENT)
}
// endregion

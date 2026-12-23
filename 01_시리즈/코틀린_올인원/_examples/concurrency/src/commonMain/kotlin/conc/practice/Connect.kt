// 노트: 34-01_플랫폼별_코루틴_연동
package conc.practice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

// region board
/** 어느 플랫폼인지 몰라요. 언제 끝낼지는 scope를 준 쪽이 정해요 */
class MenuBoard(private val scope: CoroutineScope, private val load: suspend () -> List<String>) {
    private val _menus = MutableStateFlow(emptyList<String>())
    val menus: StateFlow<List<String>> = _menus.asStateFlow()

    fun refresh() {
        scope.launch { _menus.value = load() }
    }
}
// endregion

// region watch
/** 코루틴을 모르는 쪽에 내주는 손잡이예요 */
fun interface Watching {
    fun stop()
}

fun <T> Flow<T>.watch(scope: CoroutineScope, show: (T) -> Unit): Watching {
    val job = onEach { show(it) }.launchIn(scope)
    return Watching { job.cancel() }
}
// endregion

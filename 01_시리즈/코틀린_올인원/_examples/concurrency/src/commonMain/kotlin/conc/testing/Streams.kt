// 노트: 33-03_Flow_테스트
package conc.testing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// region search
/** 300ms 동안 글자가 바뀌지 않으면 찾는다 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
fun search(typed: Flow<String>, find: suspend (String) -> String): Flow<String> =
    typed.debounce(300.milliseconds).distinctUntilChanged().mapLatest(find)
// endregion

// region board
class OrderBoard {
    private val _orders = MutableStateFlow(emptyList<String>())
    val orders: StateFlow<List<String>> = _orders.asStateFlow()

    private val _bells = MutableSharedFlow<String>()
    val bells: SharedFlow<String> = _bells.asSharedFlow()

    suspend fun accept(order: String) {
        delay(100.milliseconds)
        _orders.update { it + order }
        _bells.emit("$order 접수")
    }
}
// endregion

// region oven
class Oven(degrees: Flow<Int>, scope: CoroutineScope) {
    val isHot: StateFlow<Boolean> = degrees
        .map { it >= 200 }
        .stateIn(scope, SharingStarted.WhileSubscribed(5.seconds), initialValue = false)
}
// endregion

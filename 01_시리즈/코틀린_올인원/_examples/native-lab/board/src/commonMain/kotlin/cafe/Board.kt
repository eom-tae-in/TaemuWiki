package cafe

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// region board
/** 주문 현황판. 안드로이드와 아이폰의 화면이 함께 쓴다 */
class Board {
    private val current = MutableStateFlow(emptyList<String>())
    val orders: StateFlow<List<String>> = current.asStateFlow()

    fun add(name: String) = current.update { it + name }
    fun finishFirst() = current.update { it.drop(1) }
}
// endregion

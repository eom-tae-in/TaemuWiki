package cafe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 주문을 받는 곳. 대기 번호를 돌려주고, 닿지 않으면 IOException을 던진다. */
fun interface Cashier {
    suspend fun order(cups: Int): Int
}

// region state
data class OrderUiState(
    val cups: Int = 0,
    val sending: Boolean = false,
    val message: String? = null,
) {
    val canOrder get() = cups > 0 && !sending
}
// endregion

// region view-model
class OrderViewModel(private val cashier: Cashier) : ViewModel() {
    private val state = MutableStateFlow(OrderUiState())
    val uiState: StateFlow<OrderUiState> = state.asStateFlow()

    fun addCup() = state.update { it.copy(cups = it.cups + 1) }

    fun messageShown() = state.update { it.copy(message = null) }

    fun order() {
        val now = state.value
        if (!now.canOrder) return
        state.update { it.copy(sending = true) }
        viewModelScope.launch { finish(now.cups) }
    }
    // endregion

    // region finish
    private suspend fun finish(cups: Int) {
        try {
            val number = cashier.order(cups)
            state.value = OrderUiState(message = "대기 번호 $number")
        } catch (offline: IOException) {
            state.update {
                it.copy(sending = false, message = "연결이 끊겼어요")
            }
        }
    }
    // endregion
}

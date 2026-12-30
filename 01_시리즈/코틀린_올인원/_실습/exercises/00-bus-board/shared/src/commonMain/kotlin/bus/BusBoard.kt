package bus

import kotlin.time.Clock
import kotlinx.coroutines.flow.StateFlow

sealed interface BoardState {
    data object Loading : BoardState
    data class Showing(val rows: List<String>, val notice: String? = null) : BoardState
    data class Empty(val reason: String) : BoardState
}

class BusBoard(
    private val stop: String,
    private val api: BusApi,
    private val store: ArrivalStore,
    private val clock: Clock,
) {
    val state: StateFlow<BoardState> get() = TODO("4단계")

    /** 서버에서 새로 받는다. 이미 받는 중이면 그냥 돌아간다 */
    suspend fun refresh(): Unit = TODO("4단계")

    /** 서버에 묻지 않고, 흐른 시간만큼 줄을 다시 적는다. 아는 것이 없으면 그대로 둔다 */
    fun tick(): Unit = TODO("4단계")
}

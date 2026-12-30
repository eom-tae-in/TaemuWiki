package bus

import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex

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
    private val refreshing = Mutex()
    private var known: Saved? = null
    private var fresh = false
    private val current = MutableStateFlow<BoardState>(BoardState.Loading)
    val state: StateFlow<BoardState> = current.asStateFlow()

    // region refresh
    suspend fun refresh() {
        if (!refreshing.tryLock()) return
        try {
            if (known == null) showSaved()
            download()
        } finally {
            refreshing.unlock()
        }
    }

    private fun showSaved() {
        val saved = store.load(stop) ?: return
        if (rowsAt(clock.now(), saved.arrivals).isEmpty()) return
        known = saved
        tick()
    }

    private suspend fun download() {
        try {
            val coming = api.load(stop)
            val now = clock.now()
            val arrivals = coming.map { Arrival(it.bus, now + it.minutes.minutes) }
            known = Saved(now, arrivals).also { store.save(stop, it) }
            fresh = true
            show(now)
        } catch (_: BusUnavailable) {
            fresh = false
            show(clock.now())
        }
    }
    // endregion

    // region tick
    fun tick() {
        if (known != null) show(clock.now())
    }

    private fun show(now: Instant) {
        val saved = known ?: Saved(now, emptyList())
        val rows = rowsAt(now, saved.arrivals)
        current.value = when {
            rows.isEmpty() -> BoardState.Empty(if (fresh) "오는 버스가 없어요" else "연결을 확인해 주세요")
            fresh -> BoardState.Showing(rows)
            else -> BoardState.Showing(rows, notice = agoText((now - saved.savedAt).inWholeMinutes))
        }
    }

    private fun agoText(minutes: Long): String =
        if (minutes < 1) "방금 전 정보예요" else "${minutes}분 전 정보예요"
    // endregion
}

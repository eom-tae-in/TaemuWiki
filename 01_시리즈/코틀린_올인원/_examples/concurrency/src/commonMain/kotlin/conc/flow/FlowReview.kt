// 노트: 29-99_Flow_복습
package conc.flow

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retry
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds

// region quiz-order
suspend fun quizOrder(): List<String> {
    val log = mutableListOf<String>()
    val even = flowOf(1, 2, 3, 4)
        .filter { log += "거름 $it"; it % 2 == 0 }
        .map { log += "바꿈 $it"; it * 10 }
        .take(1)
    log += "만듦"
    even.collect { log += "받음 $it" }
    return log
}
// endregion

// region quiz-slow
private val quick: Flow<Int> = flow {
    for (number in 1..3) {
        emit(number)
        delay(50.milliseconds)
    }
}

private suspend fun slowly(number: Int): Int {
    delay(120.milliseconds)
    return number
}

@OptIn(ExperimentalCoroutinesApi::class)
suspend fun quizSlow(): List<List<Int>> = listOf(
    quick.map { slowly(it) }.toList(),
    quick.conflate().map { slowly(it) }.toList(),
    quick.mapLatest { slowly(it) }.toList(),
)
// endregion

// region quiz-failure
suspend fun quizFailure(): List<String> {
    val log = mutableListOf<String>()
    flow {
        log += "시작"
        emit(1)
        throw NetworkException("끊김")
    }
        .retry(1)
        .onCompletion { cause -> log += "완료 ${cause?.message}" }
        .catch { emit(-1) }
        .collect { log += "받음 $it" }
    return log
}
// endregion

// region search-types
sealed interface SearchState {
    data object Idle : SearchState

    data class Loading(val query: String) : SearchState

    data class Found(val query: String, val books: List<String>) : SearchState

    data class Failed(val query: String) : SearchState
}

fun interface BookApi {
    suspend fun search(query: String): List<String>
}
// endregion

// region search-field
class SearchField {
    private val listeners = mutableListOf<(String) -> Unit>()
    val listenerCount get() = listeners.size

    fun type(text: String) = listeners.toList().forEach { it(text) }

    fun texts(): Flow<String> = callbackFlow {
        val listener: (String) -> Unit = { trySend(it) }
        listeners += listener
        awaitClose { listeners -= listener }
    }.conflate()
}
// endregion

// region search-one
private fun BookApi.states(query: String): Flow<SearchState> =
    flow<SearchState> { emit(SearchState.Found(query, search(query))) }
        .retry(1) { it is NetworkException }
        .catch { e -> if (e is NetworkException) emit(SearchState.Failed(query)) else throw e }
        .onStart { emit(SearchState.Loading(query)) }
// endregion

// region search-all
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
fun searchStates(texts: Flow<String>, api: BookApi, context: CoroutineContext): Flow<SearchState> = texts
    .map { it.trim() }
    .debounce(300.milliseconds)
    .distinctUntilChanged()
    .flatMapLatest { query -> if (query.isEmpty()) flowOf(SearchState.Idle) else api.states(query) }
    .flowOn(context)
// endregion

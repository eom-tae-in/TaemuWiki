// 노트: 29-03_Flow_연산자
package conc.flow

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.zip
import kotlin.time.Duration.Companion.milliseconds

// region steps
val steps = flowOf(3, 0, 0, 5, 5, 2)

suspend fun stepReports(): List<List<Any>> = listOf(
    steps.filter { it > 0 }.map { "${it}걸음" }.toList(),
    steps.distinctUntilChanged().toList(),
    steps.runningFold(0) { total, now -> total + now }.toList(),
    steps.transform { if (it > 3) { emit("많이"); emit(it) } }.toList(),
)
// endregion

// region two-sources
fun prices(): Flow<Int> = flow {
    for (price in listOf(100, 200, 300)) { delay(100.milliseconds); emit(price) }
}

fun rates(): Flow<Int> = flow {
    for (rate in listOf(10, 20)) { delay(140.milliseconds); emit(rate) }
}

suspend fun zipped() = prices().zip(rates()) { price, rate -> "$price×$rate" }.toList()

suspend fun combined() = prices().combine(rates()) { price, rate -> "$price×$rate" }.toList()

suspend fun merged() = merge(prices(), rates()).toList()
// endregion

// region results
fun results(word: String): Flow<String> = flow {
    delay(100.milliseconds)
    emit("$word 1")
    delay(100.milliseconds)
    emit("$word 2")
}

fun words(): Flow<String> = listOf("코", "코틀").asFlow().onEach { delay(150.milliseconds) }
// endregion

// region flatten
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun flattened(): Map<String, List<String>> = mapOf(
    "Concat" to words().flatMapConcat { results(it) }.toList(),
    "Merge" to words().flatMapMerge { results(it) }.toList(),
    "Latest" to words().flatMapLatest { results(it) }.toList(),
)
// endregion

// region typing
fun typing(): Flow<String> = flow {
    for (text in listOf("ㅋ", "코", "코틀")) { emit(text); delay(50.milliseconds) }
    delay(500.milliseconds)
    emit("코틀린")
}
// endregion

// region search-box
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
fun searchResults(typed: Flow<String>, search: suspend (String) -> String): Flow<String> =
    typed
        .debounce(300.milliseconds)
        .distinctUntilChanged()
        .mapLatest { word -> search(word) }
// endregion

// region own
fun Flow<Int>.averageOf(size: Int): Flow<Double> = flow {
    val window = ArrayDeque<Int>()
    collect { value ->
        window.addLast(value)
        if (window.size > size) window.removeFirst()
        if (window.size == size) emit(window.average())
    }
}
// endregion

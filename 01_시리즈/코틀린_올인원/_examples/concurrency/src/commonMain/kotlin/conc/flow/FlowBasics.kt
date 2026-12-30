// 노트: 29-02_Flow_기초
package conc.flow

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.count
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.fold
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlin.time.Duration.Companion.milliseconds

// region pages
fun titles(log: MutableList<String>): Flow<String> = flow {
    for (page in 1..2) {
        log += "내려받기: ${page}쪽"
        emit("${page}쪽")
    }
    log += "내려받기: 끝"
}.map { page -> decorate(page, log) }

private fun decorate(page: String, log: MutableList<String>): String {
    log += "다듬기: $page"
    return "《$page》"
}
// endregion

// region read-once
suspend fun readOnce(log: MutableList<String>) {
    val titles = titles(log)
    log += "화면: 흐름을 만듦"
    titles.collect { title -> log += "화면: $title 보여 줌" }
    log += "화면: 다음 줄"
}
// endregion

// region read-twice
suspend fun readTwice(log: MutableList<String>) {
    val titles = titles(log)
    log += "화면: 첫 쪽은 ${titles.first()}"
    log += "화면: 모두 ${titles.count()}쪽"
}
// endregion

// region builders
val fixed: Flow<String> = flowOf("월", "화", "수")
val fromRange: Flow<Int> = (1..3).asFlow()
val built: Flow<Int> = flow {
    emit(1)
    delay(100.milliseconds)
    emit(2)
}
// endregion

// region terminals
suspend fun terminals(): List<Any?> = listOf(
    fromRange.toList(),
    fromRange.first { it > 1 },
    fromRange.firstOrNull { it > 5 },
    fromRange.fold(0) { sum, number -> sum + number },
)
// endregion

// region launch-in
suspend fun twoStreams(log: MutableList<String>) = coroutineScope {
    built.onEach { log += "숫자 $it" }.launchIn(this)
    fixed.onEach { delay(40.milliseconds); log += "요일 $it" }.launchIn(this)
    log += "둘 다 시작함"
}
// endregion

// region forgotten
suspend fun forgotten(log: MutableList<String>) {
    fixed.onEach { log += "저장: $it" }
    log += "저장했다고 생각함"
}
// endregion

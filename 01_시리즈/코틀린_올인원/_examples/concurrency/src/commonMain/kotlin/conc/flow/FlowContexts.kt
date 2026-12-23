// 노트: 29-04_Flow_컨텍스트와_flowOn
package conc.flow

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

// region where
private suspend fun here(): String = currentCoroutineContext()[CoroutineName]?.name ?: "이름 없음"

fun report(log: MutableList<String>): Flow<Int> = flow {
    log += "읽기: ${here()}"
    emit(1)
}
// endregion

// region follows
suspend fun followsCollector(log: MutableList<String>) {
    val report = report(log)
    withContext(CoroutineName("화면")) { report.collect { log += "보기: ${here()}" } }
    withContext(CoroutineName("테스트")) { report.collect { log += "보기: ${here()}" } }
}
// endregion

// region flow-on
suspend fun splitWork(log: MutableList<String>) = withContext(CoroutineName("화면")) {
    report(log)
        .map { log += "정렬: ${here()}"; it }
        .flowOn(Dispatchers.Default + CoroutineName("일꾼"))
        .map { log += "꾸미기: ${here()}"; it }
        .collect { log += "보기: ${here()}" }
}
// endregion

// region wrong
fun wrongReport(): Flow<Int> = flow {
    withContext(Dispatchers.Default) {
        emit(1)
    }
}
// endregion

// region right
fun rightReport(readFile: () -> Int): Flow<Int> = flow { emit(readFile()) }.flowOn(Dispatchers.Default)

fun halfReport(readFile: () -> Int): Flow<Int> = flow {
    val value = withContext(Dispatchers.Default) { readFile() }
    emit(value)
}
// endregion

suspend fun violationMessage(): String? =
    try { wrongReport().first(); null } catch (e: IllegalStateException) { e.message }

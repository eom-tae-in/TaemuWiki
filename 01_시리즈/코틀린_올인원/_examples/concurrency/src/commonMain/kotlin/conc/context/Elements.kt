// 노트: 26-01_코루틴_컨텍스트
package conc.context

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

// region pick
fun contextParts(): List<String> {
    val context = CoroutineName("주문") + Job()
    return listOf(
        "이름: ${context[CoroutineName]?.name}",
        "Job: ${if (context[Job] != null) "있음" else "없음"}",
        "디스패처: ${if (context[ContinuationInterceptor] != null) "있음" else "없음"}",
    )
}
// endregion

// region override
fun lastOneWins(): List<String?> {
    val base = CoroutineName("기본") + Dispatchers.Default
    val changed = base + CoroutineName("바꿈")
    val removed = changed.minusKey(CoroutineName)
    return listOf(base, changed, removed).map { it[CoroutineName]?.name }
}
// endregion

// region inherit
suspend fun nameHere(): String? = currentCoroutineContext()[CoroutineName]?.name

suspend fun inheritance(): List<String> {
    val log = mutableListOf<String>()
    withContext(CoroutineName("부모")) {
        launch { log += "물려받은 자식: ${nameHere()}" }
        launch(CoroutineName("따로 지은 이름")) { log += "바꿔 적은 자식: ${nameHere()}" }
        log += "본문: ${nameHere()}"
    }
    log += "바깥: ${nameHere()}"
    return log
}
// endregion

// region own-job
suspend fun jobIsNotInherited(): List<Boolean> = coroutineScope {
    val parent = currentCoroutineContext()[Job]
    var childJob: Job? = null
    val child = launch { childJob = currentCoroutineContext()[Job] }
    val isChildOfParent = parent?.children?.contains(child) == true
    child.join()
    listOf(childJob === parent, childJob === child, isChildOfParent)
}
// endregion

// region custom
class TraceId(val value: String) : AbstractCoroutineContextElement(TraceId) {
    companion object Key : CoroutineContext.Key<TraceId>
}

suspend fun logLine(message: String): String =
    "[${currentCoroutineContext()[TraceId]?.value ?: "-"}] $message"
// endregion

// region request
suspend fun handleRequest(id: String): List<String> = withContext(TraceId(id)) {
    val stock = async { logLine("재고 확인") }
    listOf(logLine("요청 받음"), stock.await(), saveOrder())
}

private suspend fun saveOrder(): String = logLine("주문 저장")
// endregion

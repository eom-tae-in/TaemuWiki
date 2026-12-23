// 노트: 26-04_Job_계층과_취소_전파
package conc.context

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// region dinner
fun CoroutineScope.cookDinner(log: MutableList<String>): Job = launch(CoroutineName("저녁")) {
    launch(CoroutineName("국")) {
        launch(CoroutineName("육수")) {
            delay(300)
            log += "육수: 우려냄"
        }
        delay(200)
        log += "국: 간 맞춤"
    }
    launch(CoroutineName("밥")) {
        delay(300)
        log += "밥: 다 됨"
    }
}
// endregion

// region cancel-whole
suspend fun cancelDinner(log: MutableList<String>): List<String> = coroutineScope {
    val dinner = cookDinner(log)
    delay(250)
    dinner.cancelAndJoin()
    log += "저녁: ${dinner.flags()}"
    log
}
// endregion

// region cancel-part
suspend fun cancelSoupOnly(log: MutableList<String>): List<String> = coroutineScope {
    val dinner = cookDinner(log)
    delay(100)
    val soup = dinner.children.first()
    soup.cancel()
    dinner.join()
    log += "국: ${soup.flags()} / 저녁: ${dinner.flags()}"
    log
}
// endregion

// region reuse
suspend fun nextSong(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val stage = Job(currentCoroutineContext().job)
    val scope = CoroutineScope(currentCoroutineContext() + stage)
    scope.launch { delay(100); log += "첫 곡 끝" }
    stage.cancelChildren()
    scope.launch { delay(100); log += "둘째 곡 끝" }.join()
    stage.cancel()
    scope.launch { log += "셋째 곡 끝" }.join()
    log
}
// endregion

// region needs-complete
suspend fun waitForHandmadeJob(): List<String?> = coroutineScope {
    val parent = Job()
    CoroutineScope(currentCoroutineContext() + parent).launch { delay(100) }
    val before = withTimeoutOrNull(1_000) { parent.join(); "끝남" }
    parent.complete()
    val after = withTimeoutOrNull(1_000) { parent.join(); "끝남" }
    listOf(before, after)
}
// endregion

// region cut-off
@Suppress("DEPRECATION")
suspend fun cutOffFromTree(): List<String> {
    val log = mutableListOf<String>()
    coroutineScope {
        launch(Job()) { delay(100); log += "나무 밖의 코루틴" }
        launch { delay(50); log += "나무 안의 코루틴" }
    }
    log += "coroutineScope 다음 줄"
    delay(100)
    return log
}
// endregion

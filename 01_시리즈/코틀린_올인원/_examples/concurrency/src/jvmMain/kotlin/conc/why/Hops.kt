// 스레드를 옮겨 다니는 코루틴 (노트 24-02_코루틴의_멘탈_모델)
package conc.why

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

// region hops
suspend fun carryAcrossThreads(): List<String> {
    val kitchen = Executors.newSingleThreadExecutor { Thread(it, "주방") }.asCoroutineDispatcher()
    val hall = Executors.newSingleThreadExecutor { Thread(it, "홀") }.asCoroutineDispatcher()
    val log = mutableListOf<String>()
    var dishes = 0

    withContext(kitchen) {
        dishes++
        log += "${Thread.currentThread().name}에서 $dishes"
    }
    withContext(hall) {
        dishes++
        log += "${Thread.currentThread().name}에서 $dishes"
    }
    kitchen.close()
    hall.close()
    return log
}
// endregion

// 스레드 하나에서 번갈아 도는 코루틴 둘 (노트 24-02_코루틴의_멘탈_모델)
package conc.why

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region two-on-one
suspend fun cookTogether(): List<String> {
    val log = mutableListOf<String>()
    coroutineScope {
        launch {
            log += "라면: 물 올리기"
            delay(100)
            log += "라면: 면 넣기"
        }
        launch {
            log += "김밥: 밥 펴기"
            delay(50)
            log += "김밥: 말기"
        }
    }
    return log
}
// endregion

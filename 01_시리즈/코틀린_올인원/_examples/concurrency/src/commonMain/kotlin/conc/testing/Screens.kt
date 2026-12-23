// 노트: 33-02_테스트_디스패처
package conc.testing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

// region hard-wired
class HardWiredReport {
    suspend fun make(): String = withContext(Dispatchers.Default) {
        delay(200.milliseconds)
        "커피 12잔"
    }
}
// endregion

// region injected
class Report(private val worker: CoroutineDispatcher = Dispatchers.Default) {
    suspend fun make(): String = withContext(worker) {
        delay(200.milliseconds)
        "커피 12잔"
    }
}
// endregion

// region screen
class MenuScreen(private val fetchMenu: suspend () -> String) {
    private val scope = MainScope()   // Dispatchers.Main을 써요

    var text = "불러오는 중"
        private set

    fun open() {
        scope.launch { text = fetchMenu() }
    }

    fun close() = scope.cancel()
}
// endregion

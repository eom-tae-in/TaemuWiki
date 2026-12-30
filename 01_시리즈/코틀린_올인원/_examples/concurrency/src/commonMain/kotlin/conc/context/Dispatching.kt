// 노트: 26-02_디스패처와_withContext
package conc.context

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// region main-safe
class WordCounter(private val compute: CoroutineDispatcher = Dispatchers.Default) {
    suspend fun count(text: String): Map<String, Int> = withContext(compute) {
        text.split(' ').filter { it.isNotBlank() }.groupingBy { it }.eachCount()
    }
}
// endregion

// region one-at-a-time
suspend fun notAMutex(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val single = Dispatchers.Default.limitedParallelism(1)
    withContext(single) {
        repeat(2) { who ->
            launch {
                log += "$who 들어옴"
                delay(20)
                log += "$who 나감"
            }
        }
    }
    log
}
// endregion

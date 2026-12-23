// 노트: 33-99_코루틴_테스트와_디버깅_복습
package conc.testing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlin.time.Duration.Companion.seconds

// region tracker
class DeliveryTracker(
    private val worker: CoroutineDispatcher = Dispatchers.Default,
    private val askPlace: suspend () -> String,
) {
    /** 10초마다 위치를 물어 바뀔 때만 알린다. 도착하면 끝난다 */
    fun places(): Flow<String> = flow {
        while (true) {
            val place = retrying(times = 3, firstWait = 1.seconds, askPlace)
            emit(place)
            if (place == "도착") return@flow
            delay(10.seconds)
        }
    }.distinctUntilChanged().flowOn(worker)
}
// endregion

package study.ch11

import kotlinx.coroutines.*
import kotlin.time.Duration.Companion.minutes

// #region reminder
/** 10분을 기다렸다가 반납 안내를 보내요. 어느 스레드에서 기다릴지는 밖에서 받아요. */
class ReturnReminder(private val waiting: CoroutineDispatcher, private val send: (String) -> Unit) {
    suspend fun remind(rentalId: String) = withContext(waiting) {
        delay(10.minutes)
        send("$rentalId 반납 시간이에요")
    }
}
// #endregion

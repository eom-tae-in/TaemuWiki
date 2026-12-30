// 스레드 하나에서 sleep과 delay (노트 25-01_중단_함수(suspend), 시각화 V16)
package conc.coroutines

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

// region blocking
fun twoBlocking(log: MutableList<String>) = runBlocking {
    launch {
        log += "커피: 물 붓기"
        Thread.sleep(200)
        log += "커피: 컵에 따르기"
    }
    launch {
        log += "토스트: 빵 넣기"
        Thread.sleep(100)
        log += "토스트: 잼 바르기"
    }
}
// endregion

// region suspending
fun twoSuspending(log: MutableList<String>) = runBlocking {
    launch {
        log += "커피: 물 붓기"
        delay(200)
        log += "커피: 컵에 따르기"
    }
    launch {
        log += "토스트: 빵 넣기"
        delay(100)
        log += "토스트: 잼 바르기"
    }
}
// endregion

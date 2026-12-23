// 구조화된 동시성 (노트 25-04_구조화된_동시성, 시각화 V19)
package conc.coroutines

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region trip
suspend fun planTrip(log: MutableList<String>) = coroutineScope {
    launch(CoroutineName("항공권")) {
        delay(300)
        log += "항공권: 예약"
    }
    launch(CoroutineName("숙소")) {
        launch(CoroutineName("사진")) {
            delay(200)
            log += "사진: 내려받음"
        }
        delay(100)
        log += "숙소: 본문 끝"
    }
    log += "여행: 본문 끝"
}
// endregion

class SoldOut(message: String) : Exception(message)

// region trip-fails
suspend fun planTripSoldOut(log: MutableList<String>) = coroutineScope {
    launch(CoroutineName("항공권")) {
        delay(100)
        log += "항공권: 매진"
        throw SoldOut("항공권이 없어요")
    }
    launch(CoroutineName("숙소")) {
        launch(CoroutineName("사진")) {
            delay(200)
            log += "사진: 내려받음"
        }
        delay(150)
        log += "숙소: 본문 끝"
    }
    log += "여행: 본문 끝"
}
// endregion

// region call-site
suspend fun tripReport(log: MutableList<String>, plan: suspend (MutableList<String>) -> Unit): List<String> {
    try {
        plan(log)
        log += "계획 완성"
    } catch (error: SoldOut) {
        log += "다시 고르기: ${error.message}"
    }
    return log
}
// endregion

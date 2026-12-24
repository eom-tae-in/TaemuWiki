// 노트: 50-03. 로거를 만들고, 값은 람다와 payload로 넘긴다.
package shop

import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.withLoggingContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext

// region logger
private val logger = KotlinLogging.logger {}

fun pay(orderId: String, amount: Int) {
    logger.debug { "결제 요청 $orderId" }
    if (amount <= 0) {
        logger.warn { "금액이 이상해요: $orderId $amount" }
        return
    }
    logger.info { "결제 완료 $orderId" }
}
// endregion

// region structured
fun paid(orderId: String, amount: Int) = logger.atInfo {
    message = "결제 완료"
    payload = mapOf("orderId" to orderId, "amount" to amount)
}
// endregion

fun failed(orderId: String, error: Exception) {
    logger.error(error) { "결제 실패 $orderId" }
}

// region context
suspend fun ship(orderId: String) = withLoggingContext("orderId" to orderId) {
    logger.info { "포장 시작" }
    withContext(Dispatchers.IO) { logger.info { "문맥 없이 넘어감" } }
    withContext(Dispatchers.IO + MDCContext()) { logger.info { "문맥과 함께 넘어감" } }
}
// endregion

// region search
fun search(keyword: String) = logger.info { "검색: $keyword" }
// endregion

fun main() {
    pay("A-17", 9000)
    pay("A-18", 0)
    paid("A-17", 9000)
    failed("A-19", IllegalStateException("카드사가 답이 없어요"))
    runBlocking { ship("A-17") }
    search("라떼\nERROR Orders [] 결제 실패 A-99")
}

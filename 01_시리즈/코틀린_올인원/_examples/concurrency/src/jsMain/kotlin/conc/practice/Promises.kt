// 노트: 34-01_플랫폼별_코루틴_연동
package conc.practice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.promise
import kotlin.js.Promise
import kotlin.time.Duration.Companion.milliseconds

// region promise
/** 자바스크립트가 부를 수 있게 프로미스로 내줘요 */
fun CoroutineScope.menuForPage(): Promise<String> = promise {
    delay(10.milliseconds)
    "라떼"
}

/** 자바스크립트가 준 프로미스를 기다려요 */
suspend fun readPage(answer: Promise<String>): String = "메뉴: ${answer.await()}"
// endregion

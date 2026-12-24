// 노트: 50-04. 코루틴 1.9에 생긴 함수를 쓰는 라이브러리.
package ledger

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

// region ledger
private val oneAtATime = Dispatchers.Default.limitedParallelism(1, "장부")

fun record(amount: Int): String = runBlocking {
    withContext(oneAtATime) { "장부에 ${amount}원" }
}
// endregion

// 노트: 50-02. 필드가 있는 예외도 부른 쪽을 되살릴 수 있게 사본 만드는 법을 알려 준다.
package cafe

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.coroutines.ExperimentalStdlibCoroutineSupportApi
import kotlin.coroutines.debug.StackTraceRecoverable
import kotlin.time.Duration.Companion.milliseconds

class BadRow(val line: Int) : Exception("${line}번째 줄")

// region recoverable
@OptIn(ExperimentalStdlibCoroutineSupportApi::class)
class RecoverableBadRow(val line: Int, cause: Throwable? = null) :
    Exception("${line}번째 줄", cause), StackTraceRecoverable<RecoverableBadRow> {
    override fun copyForStackTraceRecovery() = RecoverableBadRow(line, this)
}
// endregion

suspend fun readRow(error: Exception): Int = withContext(Dispatchers.Default) {
    delay(1.milliseconds)
    throw error
}

suspend fun importMenu(error: Exception): String = "${readRow(error)}원"

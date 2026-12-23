// 노트: 62-05_GlobalScope로_인한_코루틴_누수
package conc.cases

import kotlinx.coroutines.delay
import java.lang.ref.WeakReference
import kotlin.time.Duration.Companion.milliseconds

// region weak
/** 닫은 화면 가운데 쓰레기 수집 뒤에도 메모리에 남아 있는 것의 수 */
suspend fun aliveAfterClosing(times: Int, newBoard: () -> OrderBoard): Int {
    val closed = List(times) { WeakReference(newBoard().apply { open(); close() }) }
    delay(100.milliseconds)
    System.gc()
    delay(100.milliseconds)
    return closed.count { it.get() != null }
}
// endregion

// 노트: 34-04_코루틴_안티패턴
@file:OptIn(DelicateCoroutinesApi::class)

package conc.practice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlin.time.Duration.Companion.milliseconds

// region global
class Receipts(private val log: MutableList<String>) {
    fun printForever(menu: String): Job = GlobalScope.launch { print(menu) }
    suspend fun print(menu: String) { delay(50.milliseconds); log += "$menu 영수증" }
}
// endregion

// region job-argument
@Suppress("DEPRECATION")
suspend fun cutLoose(log: MutableList<String>) {
    coroutineScope {
        launch(Job()) { delay(50.milliseconds); log += "저장 끝" }
    }
    log += "화면 닫기"
}

suspend fun stayInside(log: MutableList<String>) {
    coroutineScope {
        launch { delay(50.milliseconds); log += "저장 끝" }
    }
    log += "화면 닫기"
}
// endregion

suspend fun askPrice(): Int { delay(100.milliseconds); return 4_500 }
suspend fun askStock(): Int { delay(100.milliseconds); return 7 }

// region async
suspend fun oneByOne(): String = coroutineScope {
    val price = async { askPrice() }.await()
    val stock = async { askStock() }.await()
    "${price}원, ${stock}잔"
}

suspend fun together(): String = coroutineScope {
    val price = async { askPrice() }
    val stock = async { askStock() }
    "${price.await()}원, ${stock.await()}잔"
}
// endregion

// region silent
suspend fun silentFailure(log: MutableList<String>) = supervisorScope {
    val saving = async { error("저장 공간이 없어요") }
    saving.join()
    log += "저장했어요"
}
// endregion

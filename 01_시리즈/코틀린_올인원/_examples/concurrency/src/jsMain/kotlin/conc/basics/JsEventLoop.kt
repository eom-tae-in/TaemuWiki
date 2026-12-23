// 자바스크립트의 이벤트 루프 순서 (노트 04-04_콜백·퓨처·이벤트_루프)
@file:Suppress("RETURN_VALUE_NOT_USED")

package conc.basics

import kotlin.js.Promise

private external fun setTimeout(handler: () -> Unit, timeout: Int): Int

// region js-order
fun jsOrder(): Promise<List<String>> = Promise { resolve, _ ->
    val log = mutableListOf<String>()
    setTimeout({
        log += "타이머"
        resolve(log)
    }, 0)
    Promise.resolve(Unit).then { log += "약속" }
    log += "지금 하던 일"
}
// endregion

// 노트: 06-04_브라우저_실행_환경
package core.foundations

import kotlinx.browser.document
import kotlin.js.Promise
import org.w3c.dom.HTMLButtonElement

// region counter
fun startCounter() {
    val button = document.querySelector("#order") as HTMLButtonElement
    var count = 0
    button.onclick = {
        count++
        button.textContent = "라테 ${count}잔"
        null
    }
}
// endregion

private external fun setTimeout(handler: () -> Unit, timeout: Int)

// region turns
fun takeTurns(report: (List<String>) -> Unit) {
    val log = mutableListOf("처음")
    setTimeout({ log += "타이머"; report(log) }, timeout = 0)
    Promise.resolve(Unit).then { log += "프로미스" }
    log += "끝"
}
// endregion

@file:OptIn(ExperimentalJsExport::class)

package menu.review

import kotlin.coroutines.cancellation.CancellationException
import kotlin.js.Promise
import kotlinx.coroutines.await

// region outside
/** 결제 창은 이미 자바스크립트로 있다. 무엇이 올지는 돌려 봐야 안다 */
@JsExport
external interface PayWindow {
    fun ask(won: Int): Promise<dynamic>
}

private fun wonFrom(raw: dynamic): Int {
    require(jsTypeOf(raw) == "number") { "금액이 숫자가 아니에요" }
    return raw.unsafeCast<Double>().toInt()
}
// endregion

// region till
@JsExport
class Till(private val payWindow: PayWindow, private var cakes: Int) {
    suspend fun sellCake(): String {
        if (cakes == 0) return "다 팔렸어요"
        cakes -= 1
        return try {
            "${wonFrom(payWindow.ask(6_500).await())}원을 받았어요"
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            cakes += 1
            "결제 실패: ${failure.message}"
        }
    }
}
// endregion

@file:OptIn(
    ExperimentalWasmJsInterop::class,
    ExperimentalJsExport::class,
)

package door.review

import kotlin.coroutines.cancellation.CancellationException
import kotlin.js.Promise
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.await
import kotlinx.coroutines.promise

// region outside
/** 결제 창은 이미 자바스크립트로 있다. 무엇이 올지는 돌려 봐야 안다 */
external interface PayWindow : JsAny {
    fun ask(won: Int): Promise<JsAny?>
}

private fun isNumber(value: JsAny?): Boolean =
    js("typeof value === 'number'")

private fun wonFrom(raw: JsAny?): Int {
    require(isNumber(raw)) { "금액이 숫자가 아니에요" }
    return raw!!.unsafeCast<JsNumber>().toInt()
}
// endregion

// region till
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

// region export
private val shop = CoroutineScope(SupervisorJob() + Dispatchers.Default)

@JsExport
fun openTill(payWindow: PayWindow, cakes: Int): JsReference<Till> =
    Till(payWindow, cakes).toJsReference()

@JsExport
fun sellCake(till: JsReference<Till>): Promise<JsAny?> =
    shop.promise { till.get().sellCake().toJsString() }
// endregion

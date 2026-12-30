@file:OptIn(ExperimentalWasmJsInterop::class)

package door.review

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest

private fun honestWindow(): PayWindow = js("({ ask: async won => won })")
private fun textWindow(): PayWindow = js("({ ask: async won => String(won) })")
private fun brokenWindow(): PayWindow = js("({ ask: async () => null.name })")

class TillTest {
    @Test
    fun oneCakeIsSoldOnce() = runTest {
        val till = Till(honestWindow(), cakes = 1)
        assertEquals(listOf("6500원을 받았어요", "다 팔렸어요"), List(2) { async { till.sellCake() } }.awaitAll())
    }

    @Test
    fun failurePutsTheCakeBack() = runTest {
        for (window in listOf(textWindow(), brokenWindow())) {
            val till = Till(window, cakes = 1)
            val first = till.sellCake()
            assertEquals("결제 실패", first.substringBefore(':'))
            assertEquals(first, till.sellCake())
        }
    }
}

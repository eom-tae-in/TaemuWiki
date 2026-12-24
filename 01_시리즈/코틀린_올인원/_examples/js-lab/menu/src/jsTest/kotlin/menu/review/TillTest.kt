package menu.review

import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest

class TillTest {
    private fun windowThat(answer: (Int) -> dynamic): PayWindow = object : PayWindow {
        override fun ask(won: Int): Promise<dynamic> = Promise.resolve(won).then { answer(it) }
    }

    @Test
    fun oneCakeIsSoldOnce() = runTest {
        val till = Till(windowThat { it }, cakes = 1)
        assertEquals(listOf("6500원을 받았어요", "다 팔렸어요"), List(2) { async { till.sellCake() } }.awaitAll())
    }

    @Test
    fun failurePutsTheCakeBack() = runTest {
        val answers = ArrayDeque(listOf<(Int) -> dynamic>({ "$it" }, { js("null").name }, { it }))
        val till = Till(windowThat { answers.removeFirst()(it) }, cakes = 1)
        assertEquals("결제 실패: 금액이 숫자가 아니에요", till.sellCake())
        assertEquals("결제 실패: Cannot read properties of null (reading 'name')", till.sellCake())
        assertEquals("6500원을 받았어요", till.sellCake())
    }
}

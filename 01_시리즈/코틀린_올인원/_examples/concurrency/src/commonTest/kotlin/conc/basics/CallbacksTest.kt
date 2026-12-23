package conc.basics

import kotlin.test.Test
import kotlin.test.assertEquals

class CallbacksTest {
    @Test
    fun loopFinishesOneTaskBeforeTheNext() {
        assertEquals(listOf("가 시작", "가 끝", "나", "가가 부탁한 일"), loopOrder())
    }

    @Test
    fun pyramidWorks() {
        val loop = EventLoop()
        val log = mutableListOf<String>()
        firstOrderPrice(Shop(loop), "다온") { log += it }
        firstOrderPrice(Shop(loop), "가람") { log += it }
        assertEquals(emptyList(), log)
        loop.run()
        assertEquals(listOf("모르는 손님", "빵 7: 3000원"), log)
    }

    @Test
    fun turnsNeedYielding() {
        assertEquals(
            listOf("라면: 물 올리기", "국수: 물 올리기", "라면: 면 넣기", "국수: 면 넣기"),
            runInTurns(mapOf("라면" to polite(), "국수" to polite())),
        )
        assertEquals(
            listOf("집안일: 설거지, 청소, 빨래", "라면: 물 올리기", "라면: 면 넣기"),
            runInTurns(mapOf("집안일" to greedy(), "라면" to polite())),
        )
    }
}

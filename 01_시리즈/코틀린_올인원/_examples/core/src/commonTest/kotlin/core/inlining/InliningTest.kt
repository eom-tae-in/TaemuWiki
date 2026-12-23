package core.inlining

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InliningTest {
    @Test
    fun cost() {
        assertEquals(listOf(30, 30, 30), listOf(sumByHand(4, 3), sumWithLambda(4, 3), sumWithObjects(4, 3)))
        val sent = mutableListOf<(String) -> String>()
        sendAll(listOf("가", "나"), "안녕") { sent += it }
        assertEquals(true, sent[0] === sent[1])
        assertEquals("안녕, 가", sent[0]("가"))
    }

    @Test
    fun inlineFunctions() {
        val log = mutableListOf<String>()
        val expandedLog = mutableListOf<String>()
        assertEquals(makeTea(log), makeTeaExpanded(expandedLog))
        assertEquals(listOf("차 시작", "물 붓기", "차 끝"), log)
        assertEquals(log, expandedLog)
        assertEquals(11, ownNames(mutableListOf()))
        assertEquals(5, withFunctionValue(mutableListOf()) { 5 })
        assertEquals(listOf("계산", "받음 7", "받음 7"), evaluatedOnce(mutableListOf()))
    }

    @Test
    fun nonLocalReturns() {
        assertEquals(-2, firstNegative(listOf(1, -2, -3)))
        assertNull(firstNegative(listOf(1)))
        val numbers = listOf(1, 0, 2)
        assertEquals("함수가 끝남 [1]", outerReturn(numbers))
        assertEquals("끝까지 [1, 2]", labelReturn(numbers))
        assertEquals("끝까지 [1, 2]", anonymousReturn(numbers))
        assertEquals(listOf(3, -1, 4), collectUntilZero(listOf(3, -5, 4, 0, 9)))
        val log = mutableListOf<String>()
        assertEquals("중간에 나감", leaveLogged(log))
        assertEquals(listOf("일 시작"), log)
        log.clear()
        assertEquals("중간에 나감", leaveSafely(log))
        assertEquals(listOf("일 시작", "일 끝"), log)
    }

    @Test
    fun noinlineAndCrossinline() {
        val buttons = Buttons()
        var clicks = 0
        assertEquals("버튼 확인", addButton(buttons, { "확인" }) { clicks++ })
        assertEquals(0, clicks)
        buttons.clickAll()
        assertEquals(1, clicks)
        assertEquals(listOf("만들기만 함", "시작", "일 2", "끝", "시작", "일 5", "끝"), taskExample())
        val failures = mutableListOf<String>()
        assertNull(tryOrNull({ require(false) { "나쁨" } }) { failures += it.message.orEmpty() })
        assertEquals(1, tryOrNull({ 1 }))
        assertEquals(listOf("나쁨"), failures)
    }

    @Test
    fun publicInline() {
        assertEquals(listOf(true, false), listOf(4.isEven, 5.isEven))
        assertEquals("String", "가".typeName)
        val metrics = Metrics()
        assertEquals(3, metrics.record("저장") { 3 })
        assertEquals(listOf("저장"), metrics.names)
        val steady = SteadyMetrics()
        assertEquals(3, steady.record("저장") { 3 })
        assertEquals(listOf("저장"), steady.names)
    }

    @Test
    fun choice() {
        val cache = Cache()
        assertEquals(listOf("값", "값"), listOf(cache.getOrSave("열쇠") { "값" }, cache.getOrSave("열쇠") { error("부르지 않아요") }))
        assertEquals(1, cache.saves)
        assertEquals(1_100, 1_000.plusTax())
        val log = mutableListOf<String>()
        debug(enabled = false, log) { error("부르지 않아요") }
        debug(enabled = true, log) { "켜짐" }
        assertEquals(listOf("켜짐"), log)
    }

    @Test
    fun review() {
        assertEquals("셋에서 나감", quizReturn(listOf(1, 2, 3, 4)))
        assertEquals("끝까지 감", quizReturn(listOf(1, 2)))
        assertEquals(listOf("바깥 시작", "시작", "몸", "끝", "바깥 끝"), quizOrder())
        val ledger = Ledger(100)
        assertEquals("2 건 결제", payAll(ledger, listOf(10, 20)))
        assertEquals(70, ledger.balance)
        assertEquals("모두 취소", payAll(ledger, listOf(30, 50)))
        assertEquals(70, ledger.balance)
        assertEquals("0원짜리가 있어 그만둠", payAll(ledger, listOf(30, 0)))
        assertEquals(70, ledger.balance)
    }
}

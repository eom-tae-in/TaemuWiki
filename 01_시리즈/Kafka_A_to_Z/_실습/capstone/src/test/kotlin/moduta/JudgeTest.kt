package moduta

import java.time.Instant
import kotlin.test.*
import moduta.contract.*
import moduta.rewards.*

/** 판정 규칙만 봐요. DB도 Kafka도 켜지 않아요. */
class JudgeTest {
    /** 고유 키가 하는 일을 흉내 낸 원장 */
    private class InMemory(private val rules: Map<String, List<Pair<Instant, Rule>>>) : Ledger {
        val inbox = HashMap<String, String>(); val paid = HashMap<String, Pair<String, Int>>(); val kept = ArrayList<String>()
        override fun receive(e: RideReturned, at: Origin) = inbox.putIfAbsent(e.tenantId + e.eventId, e.content)
        override fun pay(e: RideReturned, rule: Rule) = paid.putIfAbsent(e.key, e.userId to rule.points)?.first
        override fun ruleAt(tenant: String, time: Instant) = rules[tenant]?.lastOrNull { it.first <= time }?.second
        override fun keep(e: RideReturned, at: Origin, reason: String) { kept += reason }
        override fun settled(at: Origin) {}
    }
    private val t0 = Instant.parse("2026-12-01T09:00:00Z")
    private val rules = mapOf("A" to listOf(Instant.EPOCH to Rule(1, 200), Instant.parse("2026-12-02T00:00:00Z") to Rule(2, 300)), "B" to listOf(Instant.EPOCH to Rule(1, 100)))
    private val ledger = InMemory(rules); private val judge = Judge(ledger); private val at = Origin("returns-0@0", "t")
    private fun event(id: String = "E1", tenant: String = "A", user: String = "U1", time: Instant = t0) = RideReturned(id, tenant, "R1", user, "B17", 9, time)

    // #region four
    @Test fun `네 줄을 읽으면 한 번만 지급하고 하나는 보관한다`() {
        val other = event(time = t0.plusSeconds(60))         // 번호는 E1인데 내용이 달라요
        val verdicts = listOf(event(), event(), event("E2"), other)
            .map { judge.handle(it, at) }
        assertEquals(listOf(Verdict.APPLIED, Verdict.REPLAY,
            Verdict.SAME_GRANT, Verdict.CONFLICT), verdicts)
        assertEquals(2, ledger.inbox.size)
        assertEquals(200, ledger.paid["A:R1"]?.second)
    }
    // #endregion
    @Test fun `지역이 다르면 대여 번호가 같아도 따로 지급한다`() {
        judge.handle(event(), at); judge.handle(event(tenant = "B"), at)
        assertEquals(listOf(200, 100), listOf("A:R1", "B:R1").map { ledger.paid[it]?.second })
    }
    @Test fun `어제 반납은 오늘 처리해도 어제 규칙으로 준다`() {
        judge.handle(event(), at); assertEquals(200, ledger.paid["A:R1"]?.second)
    }
    @Test fun `규칙이 없는 지역은 예외가 나서 격리로 간다`() { assertFailsWith<NoRule> { judge.handle(event(tenant = "C"), at) } }
    @Test fun `같은 반납에 손님이 다르면 보관한다`() {
        judge.handle(event(), at); assertEquals(Verdict.CONFLICT, judge.handle(event("E3", user = "U9"), at))
    }
}

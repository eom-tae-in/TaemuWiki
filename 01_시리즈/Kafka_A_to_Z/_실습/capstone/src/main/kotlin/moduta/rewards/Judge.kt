package moduta.rewards

import java.time.Instant
import moduta.contract.*
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

enum class Verdict { APPLIED, REPLAY, SAME_GRANT, CONFLICT }
data class Rule(val version: Int, val points: Int)
class NoRule(tenant: String) : RuntimeException("$tenant 지역의 지급 규칙이 없어요")

/** 원장이 해 줘야 하는 일. 판정하는 코드는 SQL을 몰라요. */
interface Ledger {
    /** 처음 보는 사건이면 적고 null, 본 적이 있으면 그때의 내용 */
    fun receive(e: RideReturned, at: Origin): String?
    /** 처음 주는 것이면 적고 null, 이미 줬으면 받은 사람 */
    fun pay(e: RideReturned, rule: Rule): String?
    fun ruleAt(tenant: String, time: Instant): Rule?
    fun keep(e: RideReturned, at: Origin, reason: String)
    fun settled(at: Origin)
}

// #region judge
/** 반납 한 건을 어떻게 할지 정해요. 여기서 적는 것은 모두 DB 트랜잭션 하나예요. */
@Service
@Profile("rewards")
class Judge(private val ledger: Ledger) {
    @Transactional
    fun handle(e: RideReturned, at: Origin): Verdict {
        val verdict = decide(e, at)
        ledger.settled(at)                    // 격리됐다 돌아온 것이면 장부를 닫아요
        return verdict
    }

    private fun decide(e: RideReturned, at: Origin): Verdict {
        ledger.receive(e, at)?.let { first -> // 1. 본 적이 있는 사건
            if (first == e.content) return Verdict.REPLAY
            ledger.keep(e, at, "같은 사건 번호, 다른 내용"); return Verdict.CONFLICT
        }
        // 2. 반납한 그때의 규칙으로 줘요. 오늘 규칙이 바뀌어도 어제 것은 어제 규칙
        val rule = ledger.ruleAt(e.tenantId, e.returnedAt)
            ?: throw NoRule(e.tenantId)
        ledger.pay(e, rule)?.let { first ->   // 3. 이미 준 반납
            if (first == e.userId) return Verdict.SAME_GRANT
            ledger.keep(e, at, "같은 반납, 다른 손님"); return Verdict.CONFLICT
        }
        return Verdict.APPLIED
    }
}
// #endregion

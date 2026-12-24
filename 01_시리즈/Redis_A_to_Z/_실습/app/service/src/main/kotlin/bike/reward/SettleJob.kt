package bike.reward

import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.LocalDate

/** 하루치 보상 정산. 서버 여러 대가 같은 때 불러도, 하다가 죽어도 돼요. */
@Component
class SettleJob(private val db: JdbcClient, private val ledger: RewardLedger, @param:Value("\${bike.settle.lease:30}") private val lease: Int) {
    // #region claim
    /** 이 날짜를 맡아요. 이미 끝났거나, 남이 맡은 기한이 안 지났으면 false예요. */
    fun claim(tenant: String, day: LocalDate, me: String): Boolean {
        db.sql("INSERT IGNORE INTO settle_run VALUES (?, ?, '', '2000-01-01', NULL)")
            .params(tenant, day).update()
        return db.sql("""
            UPDATE settle_run
            SET owner_name = ?, lease_until = NOW(3) + INTERVAL ? SECOND
            WHERE tenant_id = ? AND work_day = ?
              AND done_at IS NULL AND lease_until < NOW(3)
            """).params(me, lease, tenant, day).update() == 1
    }
    // #endregion

    // #region run
    /** 지급한 수를 돌려줘요. 못 맡았으면 0이에요. */
    fun run(tenant: String, day: LocalDate, me: String): Int {
        if (!claim(tenant, day, me)) return 0
        var paid = 0
        while (true) {
            val rides = ledger.unpaid(tenant, day, day.plusDays(1), 100)
            if (rides.isEmpty()) break
            rides.forEach { if (ledger.pay(it)) paid++ }     // 고유 키가 두 번을 막아요
            if (!keep(tenant, day, me)) return paid          // 기한을 넘겨 남이 맡았어요
        }
        db.sql("UPDATE settle_run SET done_at = NOW(3) WHERE tenant_id = ? AND work_day = ?")
            .params(tenant, day).update()
        return paid
    }
    // #endregion

    private fun keep(tenant: String, day: LocalDate, me: String) = db.sql(
        "UPDATE settle_run SET lease_until = NOW(3) + INTERVAL ? SECOND WHERE tenant_id = ? AND work_day = ? AND owner_name = ? AND done_at IS NULL"
    ).params(lease, tenant, day, me).update() == 1

    /** 매일 새벽 2시 10분. 어제만이 아니라 지난 사흘의 빠진 것도 함께 봐요. */
    @Scheduled(cron = "\${bike.settle.cron:-}", zone = "Asia/Seoul")
    fun nightly() {
        val today = LocalDate.now(java.time.ZoneId.of("Asia/Seoul")); val me = ProcessHandle.current().pid().toString()
        for (tenant in db.sql("SELECT DISTINCT tenant_id FROM rider").query(String::class.java).list().filterNotNull()) {
            run(tenant, today.minusDays(1), me)
            ledger.unpaid(tenant, today.minusDays(3), today, 1_000).forEach(ledger::pay)
        }
    }
}

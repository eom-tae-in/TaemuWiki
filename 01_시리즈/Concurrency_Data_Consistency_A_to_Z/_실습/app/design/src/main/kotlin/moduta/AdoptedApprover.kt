package moduta

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate

/** 이 책이 고른 설계. 자전거, 승인, 자물쇠 명령이 함께 남거나 함께 사라져요. */
// #region adopted
@Component
@ConditionalOnProperty(name = ["moduta.approver"], havingValue = "adopted")
class AdoptedApprover(
    private val jdbc: JdbcClient,
    private val tx: TransactionTemplate,
) : Approver {
    override fun attempt(c: Approve, seen: Int): Approved = tx.execute {
        if (hold(c, seen) != 1) throw Lost()          // 이 한 행이 승자를 정해요
        Approved(Ids.approval(), c.bikeId(), seen + 1, "HELD").also {
            saveApproval(c, it)                       // 같은 키면 여기서 져요
            saveUnlockJob(c, it)                      // 장치는 커밋한 뒤에 불러요
        }
    }!!
    // #endregion

    // #region hold
    private fun hold(c: Approve, seen: Int) = jdbc.sql(
        """
        UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
        WHERE tenant_id = ? AND bike_id = ?
          AND bike_state = 'AVAILABLE' AND version_no = ?
        """,
    ).params(c.tenantId(), c.bikeId(), seen).update()
    // #endregion

    private fun saveApproval(c: Approve, a: Approved) = jdbc.sql("INSERT INTO approval VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)")
        .params(c.tenantId(), a.approvalId(), c.riderId(), c.key(), c.bikeId(), a.heldVersion()).update()

    private fun saveUnlockJob(c: Approve, a: Approved) = jdbc.sql("INSERT INTO unlock_job VALUES (?, ?, ?, ?, ?, 'READY', 0, '-', CURRENT_TIMESTAMP(6))")
        .params(c.tenantId(), a.approvalId(), "UNLOCK-" + a.approvalId(), c.bikeId(), a.heldVersion()).update()
}

package modutta.stats

import java.time.ZoneId
import modutta.events.RideReturned
import modutta.events.Topics
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper

/** 하루 반납 수. 판(version)을 바꿔 켜면 새 그룹으로 처음부터 읽어 새 판에 쌓아요. */
@Component
@ConditionalOnExpression("'\${modutta.events}' == 'kafka' and '\${modutta.roles}'.contains('stats')")
class StatsListener(private val db: JdbcClient, private val json: JsonMapper, private val tx: TransactionTemplate,
                    @Value("\${modutta.stats.version}") private val version: String) {
    // #region count
    @KafkaListener(topics = [Topics.RIDES], groupId = "stats-\${modutta.stats.version}")
    fun on(body: String) {
        val e = RideReturned.read(json, body).orElse(null) ?: return
        tx.executeWithoutResult {                               // "봤다"와 "셌다"를 함께 커밋해요
            val first = db.sql("""
                INSERT INTO counted_returns(version, tenant_id, ride_id)
                VALUES (?, ?, ?) ON CONFLICT DO NOTHING""")     // 사건이 아니라 대여로 가려요
                .params(version, e.tenant, e.ride).update()
            val day = e.returnedAt.atZoneSameInstant(KOREA).toLocalDate()     // 날짜는 한국 시간으로
            if (first == 1) db.sql("""
                INSERT INTO daily_returns VALUES (?, ?, ?, 1)
                ON CONFLICT (version, tenant_id, day)
                DO UPDATE SET returns = daily_returns.returns + 1""")
                .params(version, e.tenant, day).update()
        }
    }
    // #endregion
    companion object { val KOREA: ZoneId = ZoneId.of("Asia/Seoul") }
}

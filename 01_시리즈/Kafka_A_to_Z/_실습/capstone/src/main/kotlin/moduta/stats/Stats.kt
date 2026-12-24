package moduta.stats

import java.time.ZoneId
import moduta.contract.*
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Profile("stats")
class Stats(private val db: JdbcClient) {
    // #region on
    /** 사건이 아니라 반납을 세요. 사건 번호가 달라도 같은 대여면 한 번이에요. */
    @KafkaListener(topics = [RETURNS], groupId = "stats")
    @Transactional
    fun on(r: ConsumerRecord<String, String>) {
        val e = try { Contract.returned(r.value()) }
            catch (broken: BrokenContract) { return }
        val day = e.returnedAt.atZone(ZoneId.of("Asia/Seoul")).toLocalDate()
        val at = Origin.of(r)
        val new = db.sql("""
            INSERT INTO counted(tenant_id, ride_id, day, event_id, origin, trace_id)
            VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING""")
            .params(e.tenantId, e.rideId, day, e.eventId, at.at, at.trace).update()
        if (new == 1) db.sql("""
            INSERT INTO daily VALUES (?, ?, 1) ON CONFLICT (tenant_id, day)
            DO UPDATE SET returns = daily.returns + 1""")
            .params(e.tenantId, day).update()
    }
    // #endregion
}

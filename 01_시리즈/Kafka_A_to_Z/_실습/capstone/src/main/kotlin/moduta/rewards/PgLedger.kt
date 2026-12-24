package moduta.rewards

import java.time.Instant
import java.time.ZoneOffset
import moduta.contract.*
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

/** 원장을 PostgreSQL에 적어요. 겹치는지는 먼저 조회하지 않고 고유 키가 알려 줘요. */
@Repository
@Profile("rewards")
class PgLedger(private val db: JdbcClient) : Ledger {
    // #region receive
    override fun receive(e: RideReturned, at: Origin): String? {
        val new = db.sql("""
            INSERT INTO inbox(tenant_id, event_id, content, origin, trace_id)
            VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING""")
            .params(e.tenantId, e.eventId, e.content, at.at, at.trace).update()
        if (new == 1) return null
        return db.sql("SELECT content FROM inbox WHERE tenant_id = ? AND event_id = ?")
            .params(e.tenantId, e.eventId).query(String::class.java).single()
    }

    override fun pay(e: RideReturned, rule: Rule): String? {
        val new = db.sql("""
            INSERT INTO payout(tenant_id, ride_id, rule, rule_version,
                               user_id, points, event_id)
            VALUES (?, ?, 'RETURN', ?, ?, ?, ?) ON CONFLICT DO NOTHING""")
            .params(e.tenantId, e.rideId, rule.version, e.userId, rule.points, e.eventId)
            .update()
        if (new == 0) return db.sql("""
            SELECT user_id FROM payout
            WHERE tenant_id = ? AND ride_id = ? AND rule = 'RETURN'""")
            .params(e.tenantId, e.rideId).query(String::class.java).single()
        db.sql("""
            INSERT INTO balance(tenant_id, user_id, points) VALUES (?, ?, ?)
            ON CONFLICT (tenant_id, user_id)
            DO UPDATE SET points = balance.points + EXCLUDED.points""")
            .params(e.tenantId, e.userId, rule.points).update()
        return null
    }
    // #endregion

    override fun ruleAt(tenant: String, time: Instant): Rule? = db.sql("""
        SELECT version, points FROM rule WHERE tenant_id = ? AND rule = 'RETURN' AND starts_at <= ? ORDER BY starts_at DESC, version DESC LIMIT 1""")
        .params(tenant, time.atOffset(ZoneOffset.UTC)).query { r, _ -> Rule(r.getInt(1), r.getInt(2)) }.optional().orElse(null)

    override fun keep(e: RideReturned, at: Origin, reason: String) {
        db.sql("INSERT INTO conflict(origin, tenant_id, ride_id, event_id, reason, content) VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING")
            .params(at.at, e.tenantId, e.rideId, e.eventId, reason, e.content).update()
    }

    override fun settled(at: Origin) { db.sql("UPDATE quarantine SET state = 'DONE' WHERE origin = ? AND state <> 'DONE'").params(at.at).update() }
}

package moduta.notify

import java.time.*
import moduta.contract.*
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component

/** 바깥 문자 서비스. 같은 번호의 요청은 한 번만 보내 준다는 약속이 있어요. */
interface Phone { fun send(idemKey: String, text: String) }

@Component
@Profile("notify")
class FakePhone(private val db: JdbcClient) : Phone {                      // 실습용. 진짜로 보내지 않고 표에 적어요
    override fun send(idemKey: String, text: String) {
        db.sql("INSERT INTO phone VALUES (?, ?) ON CONFLICT (idem_key) DO UPDATE SET calls = phone.calls + 1").params(idemKey, text).update()
    }
}

@Component
@Profile("notify")
class Notify(private val db: JdbcClient, private val phone: Phone) {
    // #region on
    /** 낡은 알림은 보내지 않아요. 토픽을 처음부터 다시 읽어도 문자가 쏟아지지 않아요. */
    @KafkaListener(topics = [RETURNS], groupId = "notify")
    fun on(r: ConsumerRecord<String, String>) {
        val e = try { Contract.returned(r.value()) }
            catch (broken: BrokenContract) { return }
        val old = e.returnedAt < Instant.now() - Duration.ofMinutes(10)
        val at = Origin.of(r)
        db.sql("""
            INSERT INTO message(tenant_id, ride_id, kind, state, origin, trace_id)
            VALUES (?, ?, 'RETURNED', ?, ?, ?) ON CONFLICT DO NOTHING""")
            .params(e.tenantId, e.rideId, if (old) "SKIPPED" else "READY", at.at, at.trace)
            .update()
        if (state(e) != "READY") return                      // 이미 보냈거나 낡았어요
        phone.send("${e.key}:RETURNED", "반납이 끝났어요. 적립은 곧 돼요")
        mark(e, "SENT")
    }
    // #endregion

    private fun state(e: RideReturned) = db.sql("SELECT state FROM message WHERE tenant_id = ? AND ride_id = ? AND kind = 'RETURNED'").params(e.tenantId, e.rideId).query(String::class.java).single()
    private fun mark(e: RideReturned, state: String) { db.sql("UPDATE message SET state = ?, at = clock_timestamp() WHERE tenant_id = ? AND ride_id = ? AND kind = 'RETURNED'").params(state, e.tenantId, e.rideId).update() }
}

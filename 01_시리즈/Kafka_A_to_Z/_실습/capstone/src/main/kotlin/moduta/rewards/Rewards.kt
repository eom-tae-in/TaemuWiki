package moduta.rewards

import io.micrometer.core.instrument.MeterRegistry
import moduta.contract.*
import moduta.platform.Halt
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import org.springframework.web.bind.annotation.*

@Component
@Profile("rewards")
class Rewards(private val judge: Judge, private val halt: Halt, private val meters: MeterRegistry) {
    // #region on
    @KafkaListener(topics = [RETURNS], groupId = "rewards")
    fun on(r: ConsumerRecord<String, String>) {
        val verdict = judge.handle(Contract.returned(r.value()), Origin.of(r))
        halt.at("rewards.paid")               // DB에는 적었고, 읽은 위치는 아직
        meters.counter("moduta.rewards", "verdict", verdict.name).increment()
    }
    // #endregion
}

/** 손님에게 보여 줄 적립의 상태. 반납이 끝난 것과 적립이 끝난 것은 다른 일이에요. */
@RestController
@Profile("rewards")
class RewardApi(private val db: JdbcClient) {
    // #region status
    @GetMapping("/rewards/{tenant}/{ride}")
    fun status(@PathVariable tenant: String, @PathVariable ride: String)
        : Map<String, Any?> {
        val paid = db.sql("""
            SELECT points FROM payout WHERE tenant_id = ? AND ride_id = ?""")
            .params(tenant, ride).query(Int::class.java).optional().orElse(null)
        val held = db.sql("""
            SELECT count(*) FROM quarantine
            WHERE record_key = ? AND state IN ('OPEN', 'SENT')""")
            .params("$tenant:$ride").query(Int::class.java).single() > 0
        val show = if (paid != null) "적립 완료"
            else if (held) "확인 중" else "적립 대기"
        return mapOf("show" to show, "points" to paid)
    }
    // #endregion
}

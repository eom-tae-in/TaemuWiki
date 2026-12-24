package moduta.desk

import java.util.concurrent.TimeUnit
import moduta.contract.*
import moduta.platform.Halt
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.producer.ProducerRecord
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*

/** 격리 창구. 격리 토픽의 사본을 장부에 모으고, 담당자가 정한 것만 다시 넣어요. */
@RestController
@Profile("desk")
class Desk(private val db: JdbcClient, private val kafka: KafkaTemplate<String, String>, private val halt: Halt) {
    // #region collect
    @KafkaListener(topics = ["$RETURNS-dlt"], groupId = "rewards-desk")
    fun collect(r: ConsumerRecord<String, String>) {
        val why = Origin.header(r, KafkaHeaders.DLT_EXCEPTION_MESSAGE) ?: "모름"
        db.sql("""
            INSERT INTO quarantine(origin, record_key, body, trace_id, reason)
            VALUES (?, ?, ?, ?, ?) ON CONFLICT (origin) DO UPDATE
            SET state = 'OPEN', failed = quarantine.failed + 1""")
            .params(origin(r), r.key(), r.value(), Origin.of(r).trace,
                why.substringAfterLast("threw exception; ").take(200)).update()
    }
    // #endregion

    /** 격리되기 전에 있던 자리. 다시 넣은 것이 또 격리돼도 처음 자리를 써요. */
    private fun origin(r: ConsumerRecord<*, *>) = Origin.header(r, ORIGIN) ?: run {
        fun number(name: String) = java.nio.ByteBuffer.wrap(r.headers().lastHeader(name).value()).let { if (it.remaining() == 4) it.int.toLong() else it.long }
        "${Origin.header(r, KafkaHeaders.DLT_ORIGINAL_TOPIC)}-${number(KafkaHeaders.DLT_ORIGINAL_PARTITION)}@${number(KafkaHeaders.DLT_ORIGINAL_OFFSET)}"
    }

    @GetMapping("/desk") fun open() = db.sql("SELECT ticket, origin, record_key, reason, state, failed FROM quarantine WHERE state <> 'DONE' ORDER BY ticket").query().listOfRows()

    // #region replay
    /** 다시 넣기. 보내다 죽으면 표시가 안 남아 다시 보내게 돼요. 두 번 가도 원장이 걸러요. */
    @PostMapping("/desk/{ticket}/replay")
    @Transactional
    fun replay(@PathVariable ticket: Long, @RequestParam who: String): String {
        val r = db.sql("""
            SELECT record_key, body, origin, trace_id FROM quarantine
            WHERE ticket = ? AND state = 'OPEN' FOR UPDATE""").params(ticket)
            .query().listOfRows().firstOrNull() ?: return "열려 있지 않아요"
        val again = ProducerRecord(RETURNS, r["record_key"] as String,
            r["body"] as String)
        again.headers().add(ORIGIN, (r["origin"] as String).toByteArray())
        again.headers().add(TRACE, (r["trace_id"] as String).toByteArray())
        kafka.send(again).get(20, TimeUnit.SECONDS)
        halt.at("desk.sent")                  // 넣기는 했고, 장부에는 아직
        db.sql("UPDATE quarantine SET state = 'SENT' WHERE ticket = ?")
            .params(ticket).update()
        db.sql("""
            INSERT INTO quarantine_log(ticket, who, did)
            VALUES (?, ?, '다시 넣음')""")
            .params(ticket, who).update()
        return "다시 넣었어요"
    }
    // #endregion
}

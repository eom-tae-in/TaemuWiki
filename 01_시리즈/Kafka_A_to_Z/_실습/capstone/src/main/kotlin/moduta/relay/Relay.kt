package moduta.relay

import io.micrometer.core.instrument.MeterRegistry
import java.sql.Connection
import java.util.concurrent.TimeUnit
import javax.sql.DataSource
import moduta.contract.TRACE
import moduta.platform.Halt
import org.apache.kafka.clients.producer.ProducerRecord
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** 편지함의 편지를 넣은 순서대로 토픽에 날라요. 여러 대를 띄워도 자물쇠를 잡은 한 대만 일해요. */
@Component
@Profile("relay")
class Relay(private val db: JdbcClient, private val source: DataSource, private val kafka: KafkaTemplate<String, String>, private val halt: Halt, meters: MeterRegistry) {
    private val log = LoggerFactory.getLogger(javaClass)
    private var mine: Connection? = null
    init {
        // #region age
        meters.gauge("moduta.outbox.oldest.seconds", this) {      // 가장 오래 기다린 편지
            db.sql("""
                SELECT coalesce(extract(epoch FROM now() - min(created_at)), 0)
                FROM outbox WHERE sent_at IS NULL""")
                .query(Double::class.java).single()
        }
        // #endregion
    }
    private data class Letter(val seq: Long, val record: ProducerRecord<String, String>)

    // #region carry
    @Scheduled(fixedDelay = 100)
    fun carry() {
        if (!holdsLock()) return                             // 다른 릴레이가 일해요
        val letters = db.sql("""
            SELECT * FROM outbox WHERE sent_at IS NULL ORDER BY seq LIMIT 200""")
            .query { r, _ -> Letter(r.getLong("seq"), ProducerRecord(
                r.getString("topic"), r.getString("record_key"), r.getString("body"))
                .apply {
                    headers().add(TRACE, r.getString("trace_id").toByteArray())
                })
            }.list()
        val answers = letters.map { it to kafka.send(it.record) }
        for ((letter, answer) in answers) {                  // 앞에서부터 답을 확인해요
            val at = try { answer.get(30, TimeUnit.SECONDS).recordMetadata }
                catch (e: Exception) {                       // 여기서 멈추고 다음 번에
                    log.warn("못 보냄: {}", e.cause?.message); return
                }
            halt.at("relay.sent.${at.topic()}")              // 답은 받았고 표시는 아직
            db.sql("UPDATE outbox SET sent_at = now(), sent_to = ? WHERE seq = ?")
                .params("${at.topic()}-${at.partition()}@${at.offset()}", letter.seq)
                .update()
        }
    }
    // #endregion

    // #region lock
    /** DB의 자물쇠를 연결 하나로 쥐고 있어요. 이 프로세스가 죽으면 저절로 풀려요. */
    private fun holdsLock(): Boolean {
        val c = mine?.takeIf { it.isValid(1) } ?: source.connection.also { mine = it }
        c.createStatement().use { s ->
            s.executeQuery("""
                SELECT EXISTS (SELECT 1 FROM pg_locks WHERE locktype = 'advisory'
                  AND objid = 49 AND granted AND pid = pg_backend_pid())
                  OR pg_try_advisory_lock(49)""").use { return it.next() && it.getBoolean(1) }
        }
    }
    // #endregion
}

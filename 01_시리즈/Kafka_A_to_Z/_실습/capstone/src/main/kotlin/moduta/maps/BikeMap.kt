package moduta.maps

import moduta.contract.*
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*

@RestController
@Profile("maps")
class BikeMap(private val db: JdbcClient) {
    // #region on
    /** 지금 것보다 버전이 클 때만 바꿔요. 늦게 온 옛 상태는 0줄을 바꿔요. */
    @KafkaListener(topics = [BIKES], groupId = "maps")
    @Transactional
    fun on(r: ConsumerRecord<String, String>) {
        val b = Contract.changed(r.value()); val at = Origin.of(r)
        val taken = db.sql("""
            INSERT INTO bike_view VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (tenant_id, bike_id) DO UPDATE
            SET state = EXCLUDED.state, version = EXCLUDED.version,
                origin = EXCLUDED.origin, seen_at = clock_timestamp()
            WHERE bike_view.version < EXCLUDED.version""")
            .params(b.tenantId, b.bikeId, b.state, b.version, at.at).update() == 1
        arrived(b, at, taken)
    }
    // #endregion

    private fun arrived(b: BikeChanged, at: Origin, taken: Boolean) {      // 무엇이 와서 어떻게 됐는지 남겨 추적에 써요
        db.sql("INSERT INTO arrival(tenant_id, bike_id, version, origin, trace_id, taken) VALUES (?, ?, ?, ?, ?, ?)").params(b.tenantId, b.bikeId, b.version, at.at, at.trace, taken).update()
    }

    @GetMapping("/map/{tenant}/{bike}")
    fun one(@PathVariable tenant: String, @PathVariable bike: String): Map<String, Any?> =
        db.sql("SELECT state, version, seen_at FROM bike_view WHERE tenant_id = ? AND bike_id = ?").params(tenant, bike).query().listOfRows().firstOrNull() ?: emptyMap()
}

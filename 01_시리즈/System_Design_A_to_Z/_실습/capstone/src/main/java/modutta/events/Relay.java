package modutta.events;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.slf4j.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** V3의 중계기. outbox 표에 적힌 사건을 Kafka로 옮겨요. */
@Component
@ConditionalOnExpression("'${modutta.events}' == 'kafka' and '${modutta.roles}'.contains('relay')")
class Relay {
    private static final Logger log = LoggerFactory.getLogger(Relay.class);
    private final JdbcClient db; private final KafkaTemplate<String, String> kafka; private final TransactionTemplate tx;
    Relay(JdbcClient db, KafkaTemplate<String, String> kafka, TransactionTemplate tx) { this.db = db; this.kafka = kafka; this.tx = tx; }
    record Row(long seq, String key, String body) {}

    // #region relay
    @Scheduled(fixedDelay = 200)
    void relay() {
        try { while (Boolean.TRUE.equals(tx.execute(t -> sendSome()))) {} }
        catch (Exception e) { log.warn("못 보냈어요. 표에 남아 있으니 다시 할게요: {}", e.toString()); }
    }

    private boolean sendSome() {
        // 서버가 여러 대여도 한 번에 한 대만 보내요. 순서를 지키려고요
        if (!db.sql("SELECT pg_try_advisory_xact_lock(29)").query(Boolean.class).single()) return false;
        var rows = db.sql("""
            SELECT seq, tenant_id || ':R' || ride_id AS key, jsonb_build_object(
                     'event_id', event_id, 'type', type, 'tenant_id', tenant_id,
                     'data', payload)::text AS body
              FROM outbox WHERE done_at IS NULL ORDER BY seq LIMIT 100""").query(Row.class).list();
        if (rows.isEmpty()) return false;
        var sent = rows.stream().map(r -> kafka.send(Topics.RIDES, r.key(), r.body())).toList();
        for (var s : sent) await(s);                    // 브로커가 "받았다"고 한 다음에
        db.sql("UPDATE outbox SET done_at = now() WHERE seq IN (:seqs)")
            .param("seqs", rows.stream().map(Row::seq).toList()).update();   // 보냈다고 적어요
        return true;
    }
    // #endregion
    private static void await(java.util.concurrent.Future<?> f) {
        try { f.get(6, TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException("브로커가 받았는지 몰라요", e); }
    }
}

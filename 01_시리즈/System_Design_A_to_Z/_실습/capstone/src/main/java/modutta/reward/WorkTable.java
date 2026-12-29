package modutta.reward;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/** V1의 후속 처리. outbox 표를 같은 프로그램이 직접 읽어 보상을 줘요. Kafka가 필요 없어요. */
@Component
@ConditionalOnProperty(name = "modutta.events", havingValue = "table", matchIfMissing = true)
class WorkTable {
    private final JdbcClient db; private final RewardService rewards; private final TransactionTemplate tx; private final JsonMapper json;
    WorkTable(JdbcClient db, RewardService rewards, TransactionTemplate tx, JsonMapper json) { this.db = db; this.rewards = rewards; this.tx = tx; this.json = json; }
    record Row(long seq, UUID eventId, String tenantId, long rideId, String payload) {}

    // #region work
    @Scheduled(fixedDelay = 300)
    void work() {
        while (Boolean.TRUE.equals(tx.execute(t -> {                  // 하나씩, 지급과 "끝냄" 표시를 함께 커밋해요
            var row = db.sql("""
                SELECT seq, event_id, tenant_id, ride_id, payload::text FROM outbox
                 WHERE done_at IS NULL ORDER BY seq LIMIT 1 FOR UPDATE SKIP LOCKED""").query(Row.class).optional();
            if (row.isEmpty()) return false;
            var e = row.get();
            rewards.onReturned(e.tenantId(), e.eventId(), e.rideId(), json.readTree(e.payload()).get("user_id").asString(), hash(e.payload()));
            db.sql("UPDATE outbox SET done_at = now() WHERE seq = ?").param(e.seq()).update();
            return true;
        }))) {}
    }
    // #endregion
    static String hash(String body) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8))).substring(0, 16); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}

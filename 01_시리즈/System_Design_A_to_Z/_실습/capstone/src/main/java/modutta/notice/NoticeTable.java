package modutta.notice;

import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

/** V1의 반납 알림. 보상과 같은 사건 표를 읽지만 "보냈다"는 제 표에 적어요. 그래서 한쪽이 늦어도 다른 쪽은 가요. */
@Component
@ConditionalOnProperty(name = "modutta.events", havingValue = "table", matchIfMissing = true)
class NoticeTable {
    private static final Logger log = LoggerFactory.getLogger(NoticeTable.class);
    private final JdbcClient db; private final RestClient sender;
    NoticeTable(JdbcClient db, RestClient.Builder http, @Value("${modutta.device.url}") String url) {
        this.db = db;
        var f = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300)).build());
        f.setReadTimeout(Duration.ofSeconds(1));
        sender = http.requestFactory(f).baseUrl(url).build();
    }
    record Row(String tenantId, long rideId) {}

    // #region work
    @Scheduled(fixedDelay = 500)
    void work() {
        var rows = db.sql("""
            SELECT tenant_id, ride_id FROM outbox o
             WHERE type = 'ride.returned' AND NOT EXISTS (SELECT FROM notices n
                   WHERE (n.tenant_id, n.ride_id) = (o.tenant_id, o.ride_id))
             ORDER BY seq LIMIT 20""").query(Row.class).list();
        for (var r : rows) {
            if (!send(r)) return;                       // 발송사가 안 받으면 다음 차례에
            db.sql("""
                INSERT INTO notices(tenant_id, ride_id)
                VALUES (?, ?) ON CONFLICT DO NOTHING""")
                .params(r.tenantId(), r.rideId()).update();
        }
    }
    // #endregion
    private boolean send(Row r) {
        try {
            sender.post().uri("/notices").header("Idempotency-Key", "RETURN:%s:R%d".formatted(r.tenantId(), r.rideId()))
                .body("반납됐어요").retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) { log.warn("발송사가 안 받았어요. 다음에 다시 보낼게요 {}", e.toString()); return false; }
    }
}

package modutta.notice;

import modutta.events.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** 반납 알림. 발송사는 우리 DB 밖이라 트랜잭션으로 묶을 수 없어요. */
@Component
@ConditionalOnExpression("'${modutta.events}' == 'kafka' and '${modutta.roles}'.contains('notice')")
class NoticeListener {
    private final JdbcClient db; private final RestClient sender; private final JsonMapper json;
    NoticeListener(JdbcClient db, RestClient.Builder http, JsonMapper json, @Value("${modutta.device.url}") String url) { this.db = db; this.sender = http.baseUrl(url).build(); this.json = json; }

    // #region send
    @KafkaListener(topics = Topics.RIDES, groupId = "notice")
    void on(String body) {
        RideReturned.read(json, body).ifPresent(e -> {
            if (db.sql("SELECT 1 FROM notices WHERE tenant_id = ? AND ride_id = ?")
                  .params(e.tenant(), e.ride()).query(Integer.class).optional().isPresent()) return;
            sender.post().uri("/notices")                       // 여기서 꺼지면 다시 보내게 돼요
                .header("Idempotency-Key", "RETURN:%s:R%d".formatted(e.tenant(), e.ride()))
                .body("반납됐어요").retrieve().toBodilessEntity();
            db.sql("INSERT INTO notices(tenant_id, ride_id) VALUES (?, ?) ON CONFLICT DO NOTHING")
                .params(e.tenant(), e.ride()).update();
        });
    }
    // #endregion
}

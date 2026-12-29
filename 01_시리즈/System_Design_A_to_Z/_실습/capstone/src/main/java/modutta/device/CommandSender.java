package modutta.device;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import modutta.rental.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

/** 적어 둔 명령을 장치로 보내고, 확인이 안 오는 대여를 "모름"으로 옮겨요. */
@Component
class CommandSender {
    private final JdbcClient db; private final RentalService rides; private final DeviceSettings set; private final RestClient device;
    CommandSender(JdbcClient db, RentalService rides, DeviceSettings set, RestClient.Builder http) {
        this.db = db; this.rides = rides; this.set = set;
        var f = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300)).build());
        f.setReadTimeout(Duration.ofSeconds(1));
        device = http.requestFactory(f).baseUrl(set.url()).build();
    }
    record Command(long id, long rideId, String tenantId, String bikeId, String kind, long generation) {}

    private final Set<String> busy = ConcurrentHashMap.newKeySet();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    // #region lanes
    /** 지역마다 따로 보내요. 한 지역이 막혀도 다른 지역의 줄은 가요. */
    @Scheduled(fixedDelayString = "${modutta.device.send-every}")
    void lanes() {
        if (!set.perRegion()) { send("%"); return; }     // 모두 한 줄로 보내던 옛 방식
        var regions = db.sql("SELECT DISTINCT tenant_id FROM stations")
                .query(String.class).list();
        for (String region : regions)
            if (busy.add(region)) workers.execute(() -> {  // 아직 안 끝난 지역은 건너뛰기
                try { send(region); } finally { busy.remove(region); }
            });
    }
    // #endregion

    // #region send
    void send(String region) {
        var mine = db.sql("""
            UPDATE lock_commands c SET lease_until = now() + interval '5 seconds', attempts = attempts + 1
              FROM rides r
             WHERE c.ride_id = r.id AND c.id IN (
                   SELECT p.id FROM lock_commands p JOIN rides q ON q.id = p.ride_id
                    WHERE p.status = 'PENDING' AND q.tenant_id LIKE ? AND (lease_until IS NULL OR lease_until < now())
                    ORDER BY p.id LIMIT 20 FOR UPDATE OF p SKIP LOCKED)
            RETURNING c.id, c.ride_id, r.tenant_id, r.bike_id, c.kind, c.generation""").param(region).query(Command.class).list();
        for (var c : mine) {                                     // 여기서는 트랜잭션도 연결도 쥐지 않아요
            try {
                device.post().uri("/commands").body(Map.of("command_id", "C" + c.id(), "tenant_id", c.tenantId(),
                    "bike_id", c.bikeId(), "kind", c.kind(), "generation", c.generation())).retrieve().toBodilessEntity();
                db.sql("UPDATE lock_commands SET status = 'SENT', sent_at = now() WHERE id = ? AND status = 'PENDING'").param(c.id()).update();
            } catch (RestClientException e) { /* 닿았는지 몰라요. 임대가 끝나면 같은 번호로 다시 보내요 */ }
        }
    }
    // #endregion

    // #region waiting
    @Scheduled(fixedDelay = 500)
    void lateConfirmations() {
        for (var step : Map.of(RideState.HELD, set.confirmWithin(), RideState.UNKNOWN, set.reviewAfter()).entrySet())
            db.sql("SELECT id FROM rides WHERE state = ? AND created_at < now() - ? * interval '1 millisecond'")
              .params(step.getKey().name(), step.getValue().toMillis()).query(Long.class).list()
              .forEach(id -> rides.move(id, step.getKey() == RideState.HELD ? RideState.UNKNOWN : RideState.REVIEW));
    }
    // #endregion
}

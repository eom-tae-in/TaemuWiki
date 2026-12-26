package moduta;

import io.micrometer.core.instrument.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

/** DB에 적힌 명령을 장치에 보내고, 반납 사건을 처리해요. 여러 개를 켜도 한 일은 한 번이에요. */
@Component
@ConditionalOnProperty(name = "app.role", havingValue = "worker")
class Worker {
    private static final Logger log = LoggerFactory.getLogger(Worker.class);
    record Job(String id, String rideId, String region, String bikeId, String status, int attempts) { }

    private final JdbcClient db; private final Rewards rewards; private final RestClient device; private final MeterRegistry meters;

    Worker(JdbcClient db, Rewards rewards, App.Settings set, MeterRegistry meters) {
        this.db = db; this.rewards = rewards; this.meters = meters; this.device = Api.client(set.deviceUrl(), set.deviceTimeout());
        Gauge.builder("moduta.commands.oldest.seconds", this, w -> w.oldest()).register(meters);
    }

    private double oldest() {
        try { return db.sql("select coalesce(extract(epoch from now() - min(created_at)), 0) from commands where status in ('READY','SENT','UNKNOWN')").query(Double.class).single(); }
        catch (RuntimeException e) { return Double.NaN; }
    }

    @Scheduled(fixedDelayString = "${app.poll}")
    void pay() { while (rewards.payNext()) meters.counter("moduta.events.done").increment(); }

    //#region send
    @Scheduled(fixedDelayString = "${app.poll}")
    void send() {
        for (Job j; (j = take()) != null; ) {
            var said = j.status().equals("READY") ? unlock(j) : ask(j);       // 한 번 보낸 것은 다시 보내지 않고 물어봐요
            log.info("command={} ride={} before={} said={}", j.id(), j.rideId(), j.status(), said);
            settle(j, said);
        }
    }

    /** 보내기 전에 SENT로 적고 커밋해요. 여기서 죽으면 다음 일꾼은 "보냈을지도 모름"으로 알고 먼저 물어봐요. */
    private Job take() {
        return db.sql("""
                update commands c set status = case status when 'READY' then 'SENT' else status end, attempts = attempts + 1,
                       next_at = now() + make_interval(secs => least(30, power(2, attempts)))
                  from (select k.id, k.status before, r.region, r.bike_id from commands k join rides r on r.id = k.ride_id
                         where k.status in ('READY','SENT','UNKNOWN') and k.next_at <= now() order by k.next_at limit 1 for update of k skip locked) due
                 where c.id = due.id returning c.id, c.ride_id, due.region, due.bike_id, due.before status, c.attempts""")
                .query(Job.class).optional().orElse(null);
    }
    //#endregion send

    private String unlock(Job j) {
        try { return device.post().uri("/device/unlock?command={c}&region={r}&bike={b}", j.id(), j.region(), j.bikeId()).retrieve().body(String.class); }
        catch (RestClientException e) { return "NO_ANSWER"; }
    }
    private String ask(Job j) {
        try { return device.get().uri("/device/commands/{c}", j.id()).retrieve().body(String.class); }
        catch (RestClientException e) { return "NO_ANSWER"; }
    }

    private void settle(Job j, String said) {
        var next = switch (said == null ? "" : said) {
            case "UNLOCKED" -> new String[] {"CONFIRMED", "RIDING", "RIDING"};
            case "REJECTED" -> new String[] {"REJECTED", "CANCELED", "AVAILABLE"};
            case "NEVER_SEEN" -> new String[] {"READY", "CHECKING", "HELD"};  // 닿은 적이 없으니 같은 번호로 다시 보내요
            default -> new String[] {"UNKNOWN", "CHECKING", "HELD"};          // 모르는 동안에는 다른 사람에게 안 줘요
        };
        db.sql("""
                with c as (update commands set status = ? where id = ?), r as (update rides set status = ? where id = ? and status in ('PENDING','CHECKING') returning region, bike_id)
                update bikes b set status = ?, version = version + 1 from r where b.region = r.region and b.id = r.bike_id and b.status <> ?""")
                .params(next[0], j.id(), next[1], j.rideId(), next[2], next[2]).update();
        meters.counter("moduta.commands", "said", String.valueOf(said)).increment();
    }
}

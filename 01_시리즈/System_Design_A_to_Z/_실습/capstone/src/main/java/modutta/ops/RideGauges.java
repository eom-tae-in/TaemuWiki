package modutta.ops;

import io.micrometer.core.instrument.*;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 이용자가 기다리는 시간을 재는 지표. HTTP 응답이 아니라 대여 표에서 세요. */
@Component
class RideGauges {
    private final JdbcClient db; private final MultiGauge count, oldest;
    private final AtomicLong readAt = new AtomicLong();
    RideGauges(JdbcClient db, MeterRegistry meters) {
        this.db = db;
        count = MultiGauge.builder("ride.waiting").description("확인을 기다리는 대여 수").register(meters);
        oldest = MultiGauge.builder("ride.waiting.oldest").baseUnit("seconds").description("그중 가장 오래된 것의 나이").register(meters);
        Gauge.builder("ride.watch.age", readAt, t -> (System.currentTimeMillis() - t.get()) / 1000.0)
            .baseUnit("seconds").description("이 지표를 마지막으로 읽은 지 얼마나 됐나").register(meters);
    }
    record Row(String tenant, String state, long n, double age) {}

    // #region gauges
    @Scheduled(fixedDelay = 1000)
    void read() {
        var rows = db.sql("""
            SELECT t.tenant, s.state, count(r.id) AS n,
                   coalesce(extract(epoch FROM now() - min(r.created_at)), 0) AS age
              FROM (VALUES ('HELD'), ('UNKNOWN'), ('REVIEW')) s(state)
             CROSS JOIN (SELECT DISTINCT tenant_id FROM stations) t(tenant)
              LEFT JOIN rides r ON r.state = s.state AND r.tenant_id = t.tenant
             GROUP BY 1, 2""").query(Row.class).list();     // 하나도 없으면 0. 줄이 사라지지 않게
        count.register(rows.stream()
            .map(r -> MultiGauge.Row.of(tags(r), r.n())).toList(), true);
        oldest.register(rows.stream()
            .map(r -> MultiGauge.Row.of(tags(r), r.age())).toList(), true);
        readAt.set(System.currentTimeMillis());
    }
    private Tags tags(Row r) { return Tags.of("tenant", r.tenant(), "state", r.state()); }
    // #endregion
}

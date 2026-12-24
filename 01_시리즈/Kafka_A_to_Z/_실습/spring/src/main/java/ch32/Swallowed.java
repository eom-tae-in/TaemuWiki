package ch32;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import lab.Pg;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.transaction.annotation.Transactional;

/** 원장은 적었는데 잔액을 더하다가 처음 한 번 실패해요. 예외를 어디서 잡느냐로 결과가 갈려요. */
public class Swallowed {
    static final AtomicInteger calls = new AtomicInteger();
    static volatile String where;

    static class Pay {
        final JdbcTemplate db;
        Pay(DataSource d) { db = new JdbcTemplate(d); }

        // #region inside
        @Transactional
        public void pay(String ride) {
            db.update("INSERT INTO payout VALUES ('A',?,'RETURN','U1',200,'E1')", ride);
            try {
                addBalance();                       // 여기서 처음 한 번 실패해요
            } catch (IllegalStateException e) {
                if (!where.equals("안에서 삼킴")) throw e;
            }                                       // 삼키면 정상 반환 → DB 커밋
        }
        // #endregion
        void addBalance() {
            if (calls.get() == 1) throw new IllegalStateException("잔액 표가 잠깐 잠겼어요");
            db.update("INSERT INTO balance VALUES ('A','U1',200) ON CONFLICT (tenant_id, user_id) DO UPDATE SET points = balance.points + 200");
        }
    }

    @EnableAutoConfiguration
    static class App {
        @Bean static Pay pay(DataSource d) { return new Pay(d); }
        @Autowired Pay pay;
        // #region outside
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) {
            calls.incrementAndGet();
            try {
                pay.pay(r.value());
            } catch (IllegalStateException e) {
                if (!where.equals("리스너에서 삼킴")) throw e;
            }                                       // 삼키면 정상 반환 → 위치 저장
        }
        // #endregion
    }

    public static void main(String[] args) throws Exception {
        say("%s%s%s%s%s", wide("", 20), wide("부른 횟수", 12), wide("원장", 8), wide("잔액", 8), "저장된 위치");
        for (String way : List.of("안에서 삼킴", "리스너에서 삼킴", "끝까지 던짐")) {
            String topic = topic("swallow", 1), group = group("swallow"); where = way; calls.set(0);
            try (var pg = new Pg("swallow", "rewards"); var app = new SpringApplicationBuilder(App.class).properties("logging.level.root=off")
                    .run("--topic=" + topic, "--group=" + group, "--spring.datasource.url=" + Pg.URL + "&currentSchema=" + pg.schema); var p = producer()) {
                send(p, topic, 0, "A:R1", "R1");
                await(20, "위치 저장", () -> Objects.equals(saved(group, topic, 0), 1L));
                say("%s%s%s%s%d", wide(way, 20), wide(calls + "번", 12), wide(pg.number("SELECT count(*) FROM payout") + "건", 8), wide(pg.number("SELECT coalesce(sum(points), 0) FROM balance") + "점", 8), saved(group, topic, 0));
            }
        }
    }
}

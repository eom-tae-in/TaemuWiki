package ch30;

import boot.Boot;
import lab.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.*;

import static lab.Lab.*;

/** 트랜잭션 안에서 Redis에 쓰고, 그 뒤에 실패하면 함께 취소되나요? */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import({RolledBack.Rides.class, RolledBack.AfterCommit.class})
public class RolledBack {
    static final String KEY = "lab05:{A:B17}:view";
    public record Changed(String view) { }

    public static class Rides {
        final JdbcClient db; final StringRedisTemplate redis; final ApplicationEventPublisher events;
        Rides(JdbcClient db, StringRedisTemplate redis, ApplicationEventPublisher events) { this.db = db; this.redis = redis; this.events = events; }

        // #region inside
        @Transactional
        public void inside(boolean fail) {
            hold();
            redis.opsForValue().set(KEY, "8:HELD");             // 트랜잭션 안에서 바로 써요
            if (fail) throw new IllegalStateException("결제 실패");
        }
        // #endregion
        // #region after
        @Transactional
        public void after(boolean fail) {
            hold();
            events.publishEvent(new Changed("8:HELD"));         // 커밋되면 하라고 맡겨요
            if (fail) throw new IllegalStateException("결제 실패");
        }
        // #endregion
        void hold() { db.sql("UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'").update(); }
        String source() { return db.sql("SELECT CONCAT(version_no, ':', bike_state) FROM bike WHERE tenant_id='A' AND bike_id='B17'").query(String.class).single(); }
    }
    public static class AfterCommit {
        final StringRedisTemplate redis;
        AfterCommit(StringRedisTemplate redis) { this.redis = redis; }
        // #region listener
        @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
        public void write(Changed e) { redis.opsForValue().set(KEY, e.view()); }
        // #endregion
    }

    public static void main(String[] args) {
        try (var lab = Lab.redis(); var road = new Relay(lab.port, 0); var db = Db.mysql("rd30", 4).run(Approvals.TABLES);
             var app = Boot.start(road.port(), db, RolledBack.class, "spring.data.redis.timeout=300ms", "spring.data.redis.connect-timeout=300ms")) {
            var rides = app.getBean(Rides.class);
            for (String how : new String[]{"트랜잭션 안에서 쓰기", "커밋 뒤에 쓰기"})
                for (boolean fail : new boolean[]{true, false}) {
                    db.run("UPDATE bike SET bike_state='AVAILABLE', version_no=7"); lab.cmd().set(KEY, "7:AVAILABLE");
                    String r = told(() -> { if (how.startsWith("커밋")) rides.after(fail); else rides.inside(fail); return "성공"; });
                    say("%s %s  원본 %s  Redis %s", pad(how + ",", 22), fail ? "뒤에서 실패:" : "끝까지 성공:", pad(rides.source(), 12), lab.cmd().get(KEY));
                }
            for (String how : new String[]{"트랜잭션 안에서 쓰기", "커밋 뒤에 쓰기"}) {
                db.run("UPDATE bike SET bike_state='AVAILABLE', version_no=7"); lab.cmd().set(KEY, "7:AVAILABLE");
                road.refuse(true); road.cut(); pause(100);              // Redis와 이어지는 길이 끊겨요
                String r = told(() -> { if (how.startsWith("커밋")) rides.after(false); else rides.inside(false); return "성공"; });
                road.refuse(false); pause(1500);
                say("%s Redis 끊김: 원본 %s Redis %s 답은 %s", pad(how + ",", 21), pad(rides.source(), 12), pad(lab.cmd().get(KEY), 12), r.split(" ")[0]);
            }
        }
    }
}

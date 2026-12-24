package ch30;

import boot.Boot;
import lab.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import static lab.Lab.*;

/** 연습문제 30: 쿠폰 100장. 남은 수를 언제 줄여야 하나요? */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import({CouponQuiz.Coupons.class, CouponQuiz.Left.class})
public class CouponQuiz {
    static final String LEFT = "shop:coupon:left";
    public record Issued(int user) { }

    public static class Coupons {
        final JdbcClient db; final StringRedisTemplate redis; final ApplicationEventPublisher events;
        Coupons(JdbcClient db, StringRedisTemplate redis, ApplicationEventPublisher events) { this.db = db; this.redis = redis; this.events = events; }
        // #region now
        @Transactional
        public void issue(int user) {
            db.sql("INSERT INTO coupon VALUES (?)").param(user).update();
            redis.opsForValue().decrement(LEFT);                  // 남은 수를 줄여요
            if (user % 4 == 0) throw new IllegalStateException("차단된 사용자");
        }
        // #endregion
        @Transactional
        public void later(int user) {
            db.sql("INSERT INTO coupon VALUES (?)").param(user).update();
            events.publishEvent(new Issued(user));
            if (user % 4 == 0) throw new IllegalStateException("차단된 사용자");
        }
    }
    public static class Left {
        final StringRedisTemplate redis; Left(StringRedisTemplate redis) { this.redis = redis; }
        @TransactionalEventListener public void down(Issued e) { redis.opsForValue().decrement(LEFT); }
    }

    public static void main(String[] args) {
        try (var lab = Lab.redis(); var road = new Relay(lab.port, 0); var db = Db.mysql("rd30c", 4).run("CREATE TABLE coupon (user_id INT PRIMARY KEY)");
             var app = Boot.start(road.port(), db, CouponQuiz.class, "spring.data.redis.timeout=300ms", "spring.data.redis.connect-timeout=300ms")) {
            var c = app.getBean(Coupons.class);
            lab.cmd().set(LEFT, "100");
            for (int u = 1; u <= 12; u++) { int user = u; told(() -> { c.issue(user); return "됨"; }); }
            show("안에서 줄이기, 12명 가운데 3명 실패:", lab, db);
            db.run("DELETE FROM coupon"); lab.cmd().set(LEFT, "100");
            for (int u = 1; u <= 12; u++) { int user = u; told(() -> { c.later(user); return "됨"; }); }
            show("커밋 뒤에 줄이기, 12명 가운데 3명 실패:", lab, db);
            road.refuse(true); road.cut(); pause(100);
            for (int u : new int[]{13, 14}) told(() -> { c.later(u); return "됨"; });
            app.close(); road.refuse(false); pause(500);
            show("이어서 Redis가 끊긴 동안 2명 더:", lab, db);
            lab.cmd().set(LEFT, "" + (100 - Integer.parseInt(db.one("SELECT COUNT(*) FROM coupon"))));
            show("원본을 세어 다시 맞춘 뒤:", lab, db);
        }
    }
    static void show(String when, Lab lab, Db db) { say("%s 발급 %s장, Redis의 남은 수 %s", pad(when, 42), db.one("SELECT COUNT(*) FROM coupon"), lab.cmd().get(LEFT)); }
}

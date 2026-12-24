package ch30;

import boot.Boot;
import lab.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cache.annotation.*;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;

import static lab.Lab.*;

/** @Transactional 안에서 @CacheEvict가 붙은 메서드를 부르면, 커밋보다 먼저 지우나요 나중에 지우나요? */
@SpringBootConfiguration
@EnableAutoConfiguration
@EnableCaching
@Import({EvictOrder.Bikes.class, EvictOrder.Checkout.class})
public class EvictOrder {
    static Lab lab; static final String KEY = "bikes::B17";

    public static class Bikes {
        final JdbcClient db;
        Bikes(JdbcClient db) { this.db = db; }
        @CacheEvict(cacheNames = "bikes", key = "#id")
        public void hold(String id) { db.sql("UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id=?").param(id).update(); }
    }
    public static class Checkout {
        final Bikes bikes;
        Checkout(Bikes bikes) { this.bikes = bikes; }
        // #region checkout
        @Transactional
        public void checkout() {
            bikes.hold("B17");              // @CacheEvict가 붙어 있어요
            // 결제, 승인 기록 …
            TransactionSynchronizationManager.registerSynchronization(new Watch());
        }
        // #endregion
    }
    static class Watch implements TransactionSynchronization {
        @Override public int getOrder() { return HIGHEST_PRECEDENCE; }
        @Override public void beforeCommit(boolean readOnly) { say("   커밋하기 직전: 캐시에 %s", there()); }
    }
    static String there() { return lab.cmd().exists(KEY) == 1 ? "옛값이 남아 있음" : "값이 없음"; }

    static class WriterConfig {
        @Bean
        RedisCacheManager cacheManager(RedisConnectionFactory redis, org.springframework.core.env.Environment env) {
            // #region aware
            var writer = RedisCacheWriter.create(redis, w -> w.immediateWrites());
            var builder = RedisCacheManager.builder(writer);
            if (env.matchesProfiles("aware"))
                builder.transactionAware();             // 넣기와 지우기를 커밋 뒤로 미뤄요
            // #endregion
            return builder.build();
        }
    }
    public static void main(String[] args) {
        try (var redis = Lab.redis(); var db = Db.mysql("rd30e", 6).run(Approvals.TABLES)) {
            lab = redis;
            for (String profile : new String[]{"plain", "aware"})
                try (var app = Boot.start(lab.port, db, EvictOrder.class, "spring.profiles.active=" + profile, "spring.main.sources=" + WriterConfig.class.getName())) {
                    lab.cmd().set(KEY, "7:AVAILABLE");
                    say(profile.equals("plain") ? "그냥" : "transactionAware()");
                    app.getBean(Checkout.class).checkout();
                    say("   커밋한 뒤:     캐시에 %s", there());
                }
        }
    }
}

package ch30;

import boot.Boot;
import lab.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static lab.Lab.*;

/** 템플릿의 multi와 exec, 그리고 DB 트랜잭션에 묶기. 결과는 언제 알 수 있나요? */
@SpringBootConfiguration
@EnableAutoConfiguration
public class RedisTransaction {
    static final String A = "lab05:{A}:held", B = "lab05:{A}:available";

    public static void main(String[] args) {
        try (var lab = Lab.redis(); var road = new Relay(lab.port, 0); var db = Db.mysql("rd30t", 4).run(Approvals.TABLES);
             var app = Boot.start(road.port(), db, RedisTransaction.class, "spring.data.redis.timeout=500ms", "logging.level.org.springframework.transaction=ERROR")) {
            var redis = app.getBean(StringRedisTemplate.class);
            say("템플릿에서 multi, exec를 따로 부르기: %s", told(() -> { redis.multi(); redis.opsForValue().increment(A); return redis.exec(); }));
            lab.cli("FLUSHDB");

            say("SessionCallback 안에서");
            // #region session
            List<Object> all = redis.execute(new SessionCallback<>() {
                @Override
                public <K, V> List<Object> execute(RedisOperations<K, V> same) {
                    @SuppressWarnings("unchecked") var ops = (StringRedisTemplate) same;
                    ops.multi();                                       // 한 연결에 묶여요
                    Long now = ops.opsForValue().increment(A);         // 아직 답이 없어서 null
                    ops.opsForValue().decrement(B);
                    say("   exec 전에 받은 값: %s", now);
                    return ops.exec();                                 // 답이 여기서 한꺼번에
                }
            });
            // #endregion
            say("   exec의 답 목록: %s", all);

            var bound = new StringRedisTemplate(app.getBean(RedisConnectionFactory.class));
            bound.setEnableTransactionSupport(true);                   // DB 트랜잭션을 따라가요
            var tx = app.getBean(TransactionTemplate.class); var jdbc = app.getBean(JdbcClient.class);
            lab.cli("FLUSHDB"); lab.cmd().set("lab05:n", "7");
            tx.executeWithoutResult(s -> {
                Long n = bound.opsForValue().increment("lab05:n");
                say("DB 트랜잭션에 묶으면\n   increment의 답 %s, 이어서 읽으면 %s", n, bound.opsForValue().get("lab05:n"));
            });
            say("   커밋한 뒤 %s", lab.cmd().get("lab05:n"));
            told(() -> tx.execute(s -> { bound.opsForValue().increment("lab05:n"); throw new IllegalStateException(); }));
            say("   되돌린 뒤 %s", lab.cmd().get("lab05:n"));
            lab.cmd().set("lab05:n", "7");
            String r = told(() -> tx.execute(s -> {
                bound.opsForValue().increment("lab05:n");
                jdbc.sql("UPDATE bike SET version_no = 8 WHERE tenant_id = 'A' AND bike_id = 'B17'").update();
                road.refuse(true); road.cut();                          // 커밋 직전에 Redis와 끊겨요
                return "DB 커밋됨";
            }));
            say("   커밋 직전에 Redis가 끊기면: %s, 원본은 %s, Redis는 그대로 %s", r, db.one("SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'"), lab.cmd().get("lab05:n"));
        }
    }
}

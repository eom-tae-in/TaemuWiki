package lab;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.resilience.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 교착이 났을 때 트랜잭션 안에서 다시 하면, 밖에서 다시 하면 무엇이 남는지 봐요. */
@Configuration @EnableAutoConfiguration @EnableResilientMethods @Import(RetryPlace.Inspect.class)
public class RetryPlace {
    static Lab lab; static final AtomicInteger tries = new AtomicInteger(); static final AtomicBoolean trap = new AtomicBoolean();

    @Service
    static class Inspect {
        final JdbcClient jdbc;
        Inspect(JdbcClient jdbc) { this.jdbc = jdbc; }
        // #region inside
        @Transactional
        void retryInside() {
            touch("B17");                              // 첫째 변경
            for (int attempt = 1; ; attempt++) {
                try { touch("B18"); return; }          // 둘째 변경에서 교착
                catch (PessimisticLockingFailureException e) {
                    if (attempt == 3) throw e;         // 실패한 문장만 다시
                }
            }
        }
        // #endregion
        // #region outside
        @Retryable(includes = PessimisticLockingFailureException.class,
                maxRetries = 2, delay = 20, jitter = 10)
        @Transactional
        public void retryOutside() {
            tries.incrementAndGet();                                                // 기록
            touch("B17");
            touch("B18");
        }
        // #endregion
        void touch(String bike) {
            if (bike.equals("B18") && trap.compareAndSet(true, false)) deadlockComing();
            jdbc.sql("UPDATE bike SET version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = ?").param(bike).update();
        }
    }

    /** 상대가 B18을 쥐고 B17을 기다리게 만들어요. 상대가 더 많이 바꿔 둬서 MySQL은 우리를 희생시켜요. */
    static volatile Thread rival;
    static void deadlockComing() {
        var holds = new CountDownLatch(1);
        rival = new Thread(() -> {
            try (var c = java.sql.DriverManager.getConnection(System.getProperty("rival.url"), System.getProperty("rival.user"), System.getProperty("rival.password")); var s = c.createStatement()) {
                c.setAutoCommit(false);
                if (!lab.mysql()) s.execute("SET deadlock_timeout = '3s'");           // PostgreSQL은 먼저 알아챈 쪽이 물러나요
                for (int i = 0; i < 50; i++) s.executeUpdate("INSERT INTO fleet_note VALUES (" + i + ")");
                s.executeUpdate("UPDATE bike SET version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B18'"); holds.countDown();
                s.executeUpdate("UPDATE bike SET version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17'"); c.commit();
            } catch (java.sql.SQLException e) { System.out.println("  상대가 희생됨: " + e.getSQLState()); }
        });
        rival.start();
        try { holds.await(3, TimeUnit.SECONDS); Thread.sleep(300); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }

    public static void main(String[] args) throws Exception {
        Lab.both(RetryPlace.class, (app, l) -> {
            lab = l; var env = app.getEnvironment();
            System.setProperty("rival.url", env.getProperty("spring.datasource.url")); System.setProperty("rival.user", env.getProperty("spring.datasource.username")); System.setProperty("rival.password", env.getProperty("spring.datasource.password"));
            var inspect = app.getBean(Inspect.class);
            Lab.say("상대가 두 대를 1씩 올리니, 우리 것까지 합치면 둘 다 9가 돼야 해요");
            show("트랜잭션 안에서 다시", inspect::retryInside);
            show("트랜잭션 밖에서 다시", inspect::retryOutside);
            Lab.must(lab.bike("B17").endsWith("9") && lab.bike("B18").endsWith("9"), "밖에서 다시 하면 9");
            Lab.say("밖에서 다시 할 때 메서드가 실행된 횟수: %d", tries.get());
        });
    }
    static void show(String name, Runnable work) throws Exception {
        lab.reset("schema.sql"); lab.jdbc.sql("DROP TABLE IF EXISTS fleet_note").update(); lab.jdbc.sql("CREATE TABLE fleet_note (id INTEGER)").update();
        trap.set(true); tries.set(0);
        String result = Lab.outcome(() -> { work.run(); return 0; }); rival.join(10_000);
        Lab.say("%-12s 결과 %-32s B17 %s, B18 %s", name, result, lab.bike("B17").replaceAll(".*·", ""), lab.bike("B18").replaceAll(".*·", ""));
    }
}

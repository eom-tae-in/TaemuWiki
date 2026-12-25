package ch40;

import static kit.Kit.*;

import com.zaxxer.hikari.HikariDataSource;
import java.util.*;
import java.util.concurrent.*;

/** 보상의 무거운 정산이 DB 연결을 다 써요. 반납은 얼마나 기다릴까요? DB가 이 앱에 열어 준 연결은 열 개예요. PostgreSQL. */
public class SharedPool {
    static HikariDataSource pool(String name, int max) {
        var d = new HikariDataSource(); d.setJdbcUrl(System.getenv("PG_URL").replace("user=postgres", "user=ride_app")); d.setMaximumPoolSize(max); d.setMinimumIdle(name.equals("rental") ? 0 : max); d.setConnectionTimeout(1000); d.setInitializationFailTimeout(-1); d.setPoolName(name); return d;
    }
    //#region heavy
    /** 정산 열 개가 저마다 1초 걸리는 조회를 두 번씩 해요. */
    static void settle(HikariDataSource rewards, ExecutorService workers) {
        for (int i = 0; i < 10; i++) workers.submit(() -> {
            for (int k = 0; k < 2; k++) try (var db = rewards.getConnection()) {
                sql(db, "SELECT pg_sleep(1)");
            }
            return null;
        });
    }
    //#endregion
    static void run(int[] w, String name, HikariDataSource rental, HikariDataSource rewards) throws Exception {
        var ms = new ArrayList<Long>(); int failed = 0;
        try (var workers = Executors.newFixedThreadPool(10)) {
            try (var warm = rewards.getConnection()) { } for (int k = 0; k < 100 && rewards.getHikariPoolMXBean().getTotalConnections() < rewards.getMaximumPoolSize(); k++) nap(20);
            settle(rewards, workers); nap(200);
            for (int i = 0; i < 10; i++) { long t = System.nanoTime(); try (var db = rental.getConnection()) { sql(db, "SELECT 1"); } catch (Exception e) { failed++; } ms.add((System.nanoTime() - t) / 1_000_000); }
        }
        row(w, name, (10 - failed) + "건", "%.1f초".formatted(Collections.max(ms) / 1000.0));
        rental.close(); if (rewards != rental) rewards.close();
    }
    public static void main(String[] args) throws Exception {
        java.util.logging.LogManager.getLogManager().reset(); ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("ROOT")).setLevel(ch.qos.logback.classic.Level.OFF);
        try (var db = pg()) { sql(db, "DROP ROLE IF EXISTS ride_app", "CREATE ROLE ride_app LOGIN CONNECTION LIMIT 10"); }
        int[] w = {42, 12}; row(w, "연결을 나누는 법", "반납 성공", "가장 오래 기다린 반납");
        var one = pool("one", 10); run(w, "한 프로그램, 풀 하나(10)", one, one);
        run(w, "한 프로그램, 반납 4 + 보상 6", pool("rental", 4), pool("rewards", 6));
        run(w, "프로그램마다 풀 10. DB의 한도는 함께 10", pool("rental", 10), pool("rewards", 10));
        run(w, "프로그램마다 풀. 반납 4 + 보상 6", pool("rental", 4), pool("rewards", 6));
        nap(200); try (var db = pg()) { sql(db, "DROP ROLE ride_app"); }
    }
}

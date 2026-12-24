package moduta;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 지도 캐시가 사라져 지도 조회가 모두 DB로 가면, 같은 DB를 쓰는 승인은 어떻게 될까요? */
class MapTakesAll {
    static final int POOL = 10, MAPS = 700, RENTS = 20, SECONDS = 6;
    static final AtomicInteger fresh = new AtomicInteger(), old = new AtomicInteger(), failed = new AtomicInteger();
    static HikariDataSource pool; static final Semaphore mapSeats = new Semaphore(3);

    public static void main(String[] args) throws Exception {
        for (String how : new String[]{"캐시가 있을 때", "지도도 모두 DB로", "지도는 자리 셋까지만"}) {
            pool = new HikariDataSource(); pool.setJdbcUrl("jdbc:postgresql://" + System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost") + ":35433/moduta"); pool.setUsername("moduta"); pool.setPassword("moduta");
            pool.setMaximumPoolSize(POOL); pool.setMinimumIdle(POOL); pool.setConnectionTimeout(2000); try (var c = pool.getConnection()) { work(c); } Thread.sleep(500);
            fresh.set(0); old.set(0); failed.set(0); var rents = new Times(); long begin = System.nanoTime();
            try (var people = Executors.newVirtualThreadPerTaskExecutor()) {
                var clock = Executors.newScheduledThreadPool(2);
                if (!how.startsWith("캐시가")) clock.scheduleAtFixedRate(() -> people.submit(() -> { map(how.startsWith("지도는")); return null; }), 0, 1_000_000 / MAPS, TimeUnit.MICROSECONDS);
                for (int i = 0; i < RENTS * SECONDS; i++) {
                    long at = begin + i * 1_000_000_000L / RENTS, wait = at - System.nanoTime(); if (wait > 0) TimeUnit.NANOSECONDS.sleep(wait);
                    people.submit(() -> { try (var c = pool.getConnection()) { work(c); rents.add(System.nanoTime() - at); } catch (SQLException e) { failed.incrementAndGet(); } });
                }
                clock.shutdownNow();
            }
            System.out.printf("%s: 승인 p50 %.0fms, p99 %.0fms, 2초 기다리다 실패 %d건 / %d건. 지도 새 값 %d번, 조금 전 값 %d번%n", how, rents.ms(50), rents.ms(99), failed.get(), RENTS * SECONDS, fresh.get(), old.get()); pool.close();
        }
    }
    // #region seats
    /** 지도가 쓸 수 있는 연결은 셋까지. 자리가 없으면 기다리지 않아요. */
    static void map(boolean limited) throws Exception {
        if (limited && !mapSeats.tryAcquire()) {
            old.incrementAndGet();                       // 가진 옛 사본을 보여 줘요
            return;
        }
        try (var c = pool.getConnection()) { work(c); fresh.incrementAndGet(); }
        catch (SQLException e) { old.incrementAndGet(); }
        finally { if (limited) mapSeats.release(); }
    }
    // #endregion
    static void work(Connection c) throws SQLException { try (var s = c.createStatement()) { s.execute("SELECT pg_sleep(0.02)"); } }
}

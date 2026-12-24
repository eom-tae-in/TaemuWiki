package moduta;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 연결 5개, 한 건에 20ms. 1초에 250건이 끝이에요. 들어오는 속도를 올리면 어디서 막힐까요? */
class WhereStuck {
    public static void main(String[] args) throws Exception {
        for (int[] c : new int[][]{{100, 5, 0}, {240, 5, 0}, {240, 5, 1}, {300, 5, 0}, {300, 10, 0}}) {
            try (var pool = new HikariDataSource()) {
                pool.setJdbcUrl("jdbc:postgresql://" + System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost") + ":35433/moduta"); pool.setUsername("moduta"); pool.setPassword("moduta");
                pool.setMaximumPoolSize(c[1]); pool.setMinimumIdle(c[1]); pool.setConnectionTimeout(2000); try (var warm = pool.getConnection()) { work(warm); } Thread.sleep(500);
                var times = new Times(); var failed = new AtomicInteger(); int total = c[0] * 5; var most = new AtomicInteger(); var random = new java.util.Random(7); double next = 0; long begin = System.nanoTime();
                try (var tasks = Executors.newVirtualThreadPerTaskExecutor()) {
                    for (int i = 0; i < total; i++) {
                        next += (c[2] == 1 ? -Math.log(1 - random.nextDouble()) : 1) * 1e9 / c[0]; long at = begin + (long) next; long wait = at - System.nanoTime(); if (wait > 0) TimeUnit.NANOSECONDS.sleep(wait);
                        tasks.submit(() -> { try (var con = pool.getConnection()) { work(con); times.add(System.nanoTime() - at); } catch (SQLException e) { failed.incrementAndGet(); } });
                        most.accumulateAndGet(pool.getHikariPoolMXBean().getThreadsAwaitingConnection(), Math::max);
                    }
                }
                System.out.printf("1초에 %d건%s, 연결 %d개: p50 %.0fms, p99 %.0fms, 연결을 기다린 줄 최대 %d, 2초 기다리다 실패 %d건%n", c[0], c[2] == 1 ? "(들쭉날쭉)" : "", c[1], times.ms(50), times.ms(99), most.get(), failed.get());
            }
        }
    }
    static void work(Connection c) throws SQLException { try (var s = c.createStatement()) { s.execute("SELECT pg_sleep(0.02)"); } }
}

package ch50;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 옛 줄 50만 개를 채우는 동안 손님이 반납을 눌러요. 한 문장으로 채우기와 나눠 채우기를 견주고, 도중에 멈췄다 이어 봐요. */
public class Backfill {
    static final int ROWS = 500_000, SLICE = 5_000;
    static void table() throws SQLException { try (var c = open()) { script(c, """
        DROP TABLE IF EXISTS rides_fill, fill_progress; CREATE TABLE rides_fill(id bigint PRIMARY KEY, returned_at timestamp, returned_on timestamptz, note int DEFAULT 0) WITH (autovacuum_enabled = false);
        INSERT INTO rides_fill(id, returned_at) SELECT g, timestamp '2026-01-01' + g * interval '1 minute' FROM generate_series(1, %d) g;
        CREATE TABLE fill_progress(job text PRIMARY KEY, last_id bigint NOT NULL); INSERT INTO fill_progress VALUES ('returned_on', 0)""".formatted(ROWS)); } try (var c = open()) { script(c, "VACUUM ANALYZE rides_fill"); } }

    // #region slice
    /** 한 조각을 채우고, 어디까지 했는지를 같은 거래에 적어요. 남은 것이 없으면 false예요. */
    static boolean slice(Connection c) throws SQLException {
        c.setAutoCommit(false);
        long last = one(c, """
            SELECT last_id FROM fill_progress WHERE job = 'returned_on' FOR UPDATE""");
        int n = write(c, """
            UPDATE rides_fill SET returned_on = returned_at AT TIME ZONE 'Asia/Seoul'
             WHERE id > ? AND id <= ? AND returned_on IS NULL""", last, last + SLICE);
        write(c, "UPDATE fill_progress SET last_id = ?", last + SLICE);
        c.commit(); filled += n;
        return last + SLICE < ROWS;
    }
    // #endregion
    static long filled = 0;

    static void run(String title, Callable<?> fill) throws Exception {
        var on = new AtomicBoolean(true); var waits = new ConcurrentLinkedQueue<Double>();
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            threads.submit(() -> { try (var pool = pool(20)) { var jobs = new ArrayList<Future<?>>();
                while (on.get()) { Thread.sleep(5); jobs.add(threads.submit(() -> { long t = System.nanoTime(); try (var c = pool.getConnection()) {
                    write(c, "UPDATE rides_fill SET note = note + 1 WHERE id = ?", 1 + ThreadLocalRandom.current().nextLong(ROWS)); waits.add((System.nanoTime() - t) / 1e6); } return null; })); }
                for (var j : jobs) j.get(); } return null; });
            Thread.sleep(500); long t = System.nanoTime(); fill.call(); double sec = (System.nanoTime() - t) / 1e9; on.set(false);
            threads.shutdown(); threads.awaitTermination(30, TimeUnit.SECONDS); var v = List.copyOf(waits);
            say("%s %5.1f초  %6.0fms  %6.0fms  %4d명", pad(title, 26), sec, percentile(v, 99), Collections.max(v), v.stream().filter(w -> w > 100).count());
        }
    }
    public static void main(String[] a) throws Exception {
        say("%s 걸린 시간  손님 p99     최대  0.1초 넘게", pad("[50만 줄 채우기]", 26));
        table(); run("한 문장으로", () -> { try (var c = open()) { return write(c, "UPDATE rides_fill SET returned_on = returned_at AT TIME ZONE 'Asia/Seoul' WHERE returned_on IS NULL"); } });
        table(); run("5,000줄씩, 사이에 20ms 쉼", () -> { try (var c = open()) { while (slice(c)) Thread.sleep(20); } return null; });
        say("[도중에 멈추고 다시]"); table(); filled = 0;
        try (var c = open()) { for (int i = 0; i < 37; i++) slice(c); }                                   // 여기서 프로그램이 죽었다고 쳐요
        try (var c = open()) { say("  멈춘 때: %,d줄 채움, 적어 둔 자리 %,d", filled, (Long) one(c, "SELECT last_id FROM fill_progress")); while (slice(c)) { }
            say("  이어서 끝냄: 모두 %,d줄, 남은 빈 줄 %d", filled, (Long) one(c, "SELECT count(*) FROM rides_fill WHERE returned_on IS NULL")); }
        System.exit(0);
    }
}

package ch50;

import static lab.Lab.*;

import java.sql.*;
import java.time.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 반납 시각을 한국 시각(timestamp)에서 어디서나 같은 순간(timestamptz)으로 바꿔요. 서버 네 대가 요청을 받는 동안 바꾸고, 실패와 틀린 답을 세요. */
public class Expand {
    static final int[] server = {1, 1, 1, 1};
    static final AtomicInteger asked = new AtomicInteger(), failed = new AtomicInteger(), wrong = new AtomicInteger(); static final AtomicLong next = new AtomicLong();
    static final ConcurrentHashMap<Long, Instant> truth = new ConcurrentHashMap<>();

    // #region versions
    /** 서버의 판(버전)마다 쓰는 칸과 읽는 칸이 달라요. */
    static String writes(int v) { return switch (v) {
        case 1  -> "SET returned_at = ? AT TIME ZONE 'Asia/Seoul'";                      // 옛 칸만
        case 2, 3 -> "SET returned_at = ? AT TIME ZONE 'Asia/Seoul', returned_on = ?";   // 두 칸 모두
        default -> "SET returned_on = ?"; }; }                                           // 새 칸만
    static String reads(int v) { return v <= 2
        ? "SELECT returned_at AT TIME ZONE 'Asia/Seoul'" : "SELECT returned_on"; }       // 3판부터 새 칸
    // #endregion

    static void request(Connection c, int v) {
        asked.incrementAndGet(); long id = next.incrementAndGet(); var now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS); var at = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
        try {
            write(c, "INSERT INTO rides_move(id) VALUES (?)", id);
            var sql = "UPDATE rides_move " + writes(v) + " WHERE id = ?";
            if (v == 2 || v == 3) write(c, sql, at, at, id); else write(c, sql, at, id);
            truth.put(id, now);
            long old = 1 + ThreadLocalRandom.current().nextLong(id);      // 남이 끝낸 대여의 반납 시각을 화면에 보여 줘요
            if (truth.containsKey(old)) { Timestamp seen = one(c, reads(v) + " FROM rides_move WHERE id = ?", old); if (seen == null || !seen.toInstant().equals(truth.get(old))) wrong.incrementAndGet(); }
        } catch (SQLException e) { failed.incrementAndGet(); }
    }
    static void stage(String title, Callable<?> work) throws Exception {
        asked.set(0); failed.set(0); wrong.set(0); work.call(); Thread.sleep(400);
        say("  %s %d%d%d%d  %5d건  %4d건  %5d건", pad(title, 34), server[0], server[1], server[2], server[3], asked.get(), failed.get(), wrong.get());
    }
    static Object roll(int to) throws Exception { for (int i = 0; i < 4; i++) { server[i] = to; Thread.sleep(300); } return null; }
    static Object sql(String s) throws Exception { try (var c = open()) { script(c, s); } return null; }
    static void fresh() throws Exception {
        next.set(0); truth.clear(); java.util.Arrays.fill(server, 1);
        sql("DROP TABLE IF EXISTS rides_move; CREATE TABLE rides_move(id bigint PRIMARY KEY, returned_at timestamp)");
        try (var c = open()) { for (int i = 0; i < 500; i++) request(c, 1); }
        say("  %s 서버 네 대  요청    실패   틀린 답", pad("", 34));
    }

    // #region fill
    static final String FILL = """
        UPDATE rides_move SET returned_on = returned_at AT TIME ZONE 'Asia/Seoul'
         WHERE returned_on IS NULL""";                       // 다시 돌려도 같은 답이에요
    // #endregion

    public static void main(String[] a) throws Exception {
        var on = new AtomicBoolean(true); var threads = Executors.newVirtualThreadPerTaskExecutor(); var pool = pool(8); var gate = new AtomicBoolean(false);
        threads.submit(() -> { for (long n = 0; on.get(); n++) { Thread.sleep(4); if (!gate.get()) continue; int s = (int) (n % 4);
            threads.submit(() -> { try (var c = pool.getConnection()) { request(c, server[s]); } return null; }); } return null; });

        say("[칸의 이름과 형식을 한 번에 바꾸기]"); fresh(); gate.set(true);
        stage("표를 바꾸고 서버를 차례로 새 판으로", () -> { sql("ALTER TABLE rides_move ALTER returned_at TYPE timestamptz USING returned_at AT TIME ZONE 'Asia/Seoul'; ALTER TABLE rides_move RENAME returned_at TO returned_on"); Thread.sleep(300); return roll(4); });

        gate.set(false); Thread.sleep(100); say("[채우기를 너무 일찍 하면]"); fresh(); gate.set(true);
        stage("새 칸 더하고 바로 채우기", () -> { sql("ALTER TABLE rides_move ADD returned_on timestamptz"); return sql(FILL); });
        stage("두 칸에 쓰는 2판으로", () -> roll(2));
        stage("새 칸을 읽는 3판으로", () -> roll(3));

        gate.set(false); Thread.sleep(100); say("[넓히고, 옮기고, 줄이기]"); fresh(); gate.set(true);
        stage("새 칸을 비운 채 더하기", () -> sql("ALTER TABLE rides_move ADD returned_on timestamptz"));
        stage("두 칸에 쓰는 2판으로", () -> roll(2));
        stage("옛 줄 채우기", () -> sql(FILL));
        try (var c = open()) { say("  두 칸이 다른 줄: %s건", (String) one(c, "SELECT count(*)::text FROM rides_move WHERE returned_on IS DISTINCT FROM returned_at AT TIME ZONE 'Asia/Seoul' AND returned_at IS NOT NULL")); }
        stage("새 칸을 읽는 3판으로", () -> roll(3));
        stage("(시험) 2판으로 돌아갔다가", () -> roll(2));
        stage("다시 3판으로", () -> roll(3));
        stage("새 칸에만 쓰는 4판으로", () -> roll(4));
        stage("(시험) 이제 2판으로 돌아가면", () -> roll(2));
        stage("4판으로 다시", () -> roll(4));
        stage("옛 칸 지우기", () -> sql("ALTER TABLE rides_move DROP returned_at"));
        on.set(false); System.exit(0);
    }
}

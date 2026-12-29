package ch52;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 인기 링크 하나의 클릭을 세는 세 가지 방법. 16명이 3초 동안 쉬지 않고 눌러요. */
public class Clicks {
    interface Count { void one(Connection c) throws SQLException; }
    // #region ways
    static void update(Connection c) throws SQLException {   // 같은 줄을 고쳐요
        write(c, "UPDATE links SET clicks = clicks + 1 WHERE code = 'hot'");
    }
    static void append(Connection c) throws SQLException {   // 줄을 하나 더해요
        write(c, "INSERT INTO click_log (code) VALUES ('hot')");
    }
    static final LongAdder box = new LongAdder();            // 서버의 메모리에 세고
    static void flush(Connection c) throws SQLException {    // 1초마다 한 번에 더해요
        long n = box.sumThenReset();
        write(c, "UPDATE links SET clicks = clicks + ? WHERE code = 'hot'", n);
    }
    // #endregion

    static void run(String title, Count way, String answer) throws Exception {
        var took = new ConcurrentLinkedQueue<Double>(); var done = new LongAdder(); long until = System.nanoTime() + 3_000_000_000L;
        try (var c = open()) { script(c, "UPDATE links SET clicks = 0; TRUNCATE click_log"); }
        try (var pool = pool(16); var people = Executors.newFixedThreadPool(16)) {
            for (int i = 0; i < 16; i++) people.submit(() -> {
                try (var c = pool.getConnection()) {
                    for (int n = 0; System.nanoTime() < until; n++) {
                        long t = System.nanoTime(); way.one(c); done.increment();
                        if (n % 16 == 0) took.add((System.nanoTime() - t) / 1e6);
                    }
                }
                return null;
            });
            people.shutdown();
            if (way == MEMORY) try (var c = open()) { while (!people.awaitTermination(1, TimeUnit.SECONDS)) flush(c); }
            people.awaitTermination(10, TimeUnit.SECONDS);
        }
        try (var c = open()) {
            long saved = ((Number) one(c, answer)).longValue(), seen = done.sum();
            say("  %s%s%s%s", pad(title, 24), pad("%,.0f건/s".formatted(seen / 3.0), 18), pad("%.2fms".formatted(percentile(new ArrayList<>(took), 99)), 12),
                saved == seen ? "모두" : "%,d건 빠짐(%.0f%%)".formatted(seen - saved, 100.0 * (seen - saved) / seen));
        }
    }
    static final Count MEMORY = c -> box.increment();

    public static void main(String[] args) throws Exception {
        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS links, click_log;
                CREATE TABLE links (code text PRIMARY KEY, clicks bigint NOT NULL DEFAULT 0);
                CREATE TABLE click_log (code text NOT NULL, at timestamptz NOT NULL DEFAULT now());
                INSERT INTO links VALUES ('hot', 0)""");
        }
        say("[인기 링크 하나를 열여섯 명이 3초 동안 누르기]");
        say("  %s%s%s%s", pad("방법", 24), pad("센 클릭", 18), pad("p99", 12), "갑자기 꺼지면 DB에 남은 것");
        run("같은 줄을 고침", Clicks::update, "SELECT clicks FROM links");
        run("한 줄씩 더함", Clicks::append, "SELECT count(*) FROM click_log");
        run("메모리에 세고 1초마다", MEMORY, "SELECT clicks FROM links");                 // 마지막 묶음은 일부러 안 내려요
    }
}

package ch50;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/** 0.01초면 끝나는 ALTER가 왜 서비스를 멈출까요? 긴 조회가 도는 동안 표를 고치고, 그사이 손님은 0.05초마다 조회해요. */
public class LockLine {
    interface Change { void run(Connection c) throws Exception; }

    /** 바꾸는 동안 손님 한 명 한 명이 얼마나 기다렸는지 */
    static void during(String title, String busy, String ask, Change change) throws Exception {
        try (var slow = open(); var hand = open(); var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            slow.setAutoCommit(false);
            if (busy != null) one(slow, busy);                          // 통계 화면이 거래를 연 채로 있어요
            var waits = new ConcurrentLinkedQueue<Double>(); long start = System.nanoTime();
            var changing = threads.submit(() -> { Thread.sleep(300); long t = System.nanoTime(); change.run(hand); return (System.nanoTime() - t) / 1e6; });
            var ending = threads.submit(() -> { Thread.sleep(2000); slow.commit(); return null; });
            for (int i = 0; i < 60; i++) {
                long due = start + i * 50_000_000L; while (System.nanoTime() < due) Thread.sleep(1);
                threads.submit(() -> { try (var c = open()) { long t = System.nanoTime(); if (ask.startsWith("SELECT")) one(c, ask); else write(c, ask); waits.add((System.nanoTime() - t) / 1e6); } return null; });
            }
            double took = changing.get(); ending.get(); threads.shutdown(); threads.awaitTermination(10, TimeUnit.SECONDS);
            say("%s %7.0fms   %7.0fms   %3d명", pad(title, 34), took, Collections.max(waits), waits.stream().filter(w -> w > 100).count());
        }
    }
    static void table() throws SQLException {
        try (var c = open()) { script(c, """
            DROP TABLE IF EXISTS rides_line; CREATE TABLE rides_line(id bigint PRIMARY KEY, bike_id text NOT NULL, state text NOT NULL, returned_at timestamp);
            INSERT INTO rides_line SELECT g, 'B' || g % 5000, 'RETURNED', timestamp '2026-12-01' + g * interval '1 second' FROM generate_series(1, 600000) g; ANALYZE rides_line"""); }
    }

    public static void main(String[] a) throws Exception {
        String busy = "SELECT count(*) FROM rides_line WHERE id < 10", ask = "SELECT state FROM rides_line WHERE id = 7";
        say("%s 바꾸는 데   가장 오래 기다림   0.1초 넘게", pad("[긴 거래가 열려 있을 때 칸 더하기]", 34)); table();
        during("그냥", busy, ask, c -> script(c, "ALTER TABLE rides_line ADD COLUMN returned_on timestamptz"));
        // #region retry
        Change patient = c -> {
            script(c, "SET lock_timeout = '100ms'");           // 0.1초 안에 못 얻으면 물러나요
            while (true) try {
                script(c, "ALTER TABLE rides_line ADD COLUMN zone text");
                return;
            } catch (SQLException e) {
                if (!"55P03".equals(e.getSQLState())) throw e; // 잠금 말고 다른 오류
                Thread.sleep(200);                             // 밀린 손님을 보내고 다시
            }
        };
        // #endregion
        during("0.1초만 기다리고 다시", busy, ask, patient);

        String write = "UPDATE rides_line SET state = 'RETURNED' WHERE id = 7";
        say(""); say("%s 바꾸는 데   가장 오래 기다림   0.1초 넘게", pad("[60만 줄, 손님은 쓰는 중]", 34));
        during("CREATE INDEX", null, write, c -> script(c, "CREATE INDEX plain ON rides_line(bike_id, returned_at)"));
        during("CREATE INDEX CONCURRENTLY", null, write, c -> script(c, "CREATE INDEX CONCURRENTLY gentle ON rides_line(bike_id, returned_at)"));
        during("비면 안 된다는 규칙을 바로", null, write, c -> script(c, "ALTER TABLE rides_line ADD CONSTRAINT now_rule CHECK (returned_at IS NOT NULL)"));
        during("새 줄만 먼저, 옛 줄은 나중에 확인", null, write, c -> {
            script(c, "ALTER TABLE rides_line ADD CONSTRAINT later CHECK (returned_at IS NOT NULL) NOT VALID");
            script(c, "ALTER TABLE rides_line VALIDATE CONSTRAINT later"); });
        during("형식을 그 자리에서 바꾸기", null, write, c -> script(c, "ALTER TABLE rides_line ALTER returned_at TYPE timestamptz USING returned_at AT TIME ZONE 'Asia/Seoul'"));
        System.exit(0);
    }
}

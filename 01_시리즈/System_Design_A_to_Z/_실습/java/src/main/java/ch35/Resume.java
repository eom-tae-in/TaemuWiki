package ch35;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.*;

/** 반납 10,000건에 200점씩. 6,500번째를 막 처리하고 프로그램이 꺼져요. 다시 켜면 어디서부터 하나요? */
public class Resume {
    static final int ALL = 10_000, DIES_AFTER = 6_500;
    static int seen, dieAt; static class Dead extends RuntimeException {}
    static void pay(Connection c, int from, int to) throws Exception {       // from 다음부터 to까지
        int until = (int) Math.min(to, (long) from + dieAt - seen);          // 꺼지기 전까지만
        int n = write(c, "INSERT INTO paid SELECT g, 200 FROM generate_series(?, ?) g", from + 1, until); seen += n;
        if (until < to || seen == dieAt) { dieAt = Integer.MAX_VALUE; throw new Dead(); }
    }
    static int place(Connection c) throws Exception { return one(c, "SELECT at FROM progress"); }
    interface Way { void go(Connection c, int chunk) throws Exception; }

    static void allAtOnce(Connection c, int chunk) throws Exception { c.setAutoCommit(false); pay(c, 0, ALL); c.commit(); }

    // #region together
    static void together(Connection c, int chunk) throws Exception {
        c.setAutoCommit(false);
        for (int at = place(c); at < ALL; at += chunk) {
            pay(c, at, at + chunk);
            write(c, "UPDATE progress SET at = ?", at + chunk);
            c.commit();                        // 지급과 진도가 함께 남아요
        }
    }
    // #endregion
    // #region apart
    static void apart(Connection c, int chunk) throws Exception {
        c.setAutoCommit(true);
        for (int at = place(c); at < ALL; at += chunk) {
            pay(c, at, at + chunk);            // 먼저 커밋되고
            write(c, "UPDATE progress SET at = ?", at + chunk);   // 진도는 나중에
        }
    }
    // #endregion
    static void fresh(Connection c) throws Exception { script(c, "DROP TABLE IF EXISTS paid, progress; CREATE TABLE paid(ride int, points int); CREATE TABLE progress(at int); INSERT INTO progress VALUES (0)"); }

    static void run(String name, Way way) throws Exception {
        try (var c = open()) { fresh(c); }
        seen = 0; dieAt = DIES_AFTER;
        for (boolean again = true; again; ) try (var c = open()) { way.go(c, 1000); again = false; } catch (Dead e) { /* 다시 켜요 */ }
        try (var c = open()) { say("%s처리한 건수 모두 %,6d   두 번 지급 %,5d건", pad(name, 24), seen, (long) one(c, "SELECT count(*) - count(DISTINCT ride) FROM paid")); }
    }
    public static void main(String[] a) throws Exception {
        run("한꺼번에 커밋", Resume::allAtOnce); run("1,000건씩, 진도도 함께", Resume::together); run("1,000건씩, 진도는 따로", Resume::apart);
        say("%n[몇 건씩 묶을까. 10,000건을 한 줄씩 넣기, 꺼지지 않음]");
        for (int round = 0; round < 2; round++) for (int chunk : new int[] {1, 100, 1_000, 10_000}) try (var c = open()) {
            fresh(c); c.setAutoCommit(false); long t = System.nanoTime();
            try (var s = c.prepareStatement("INSERT INTO paid VALUES (?, 200)")) {
                for (int i = 1; i <= ALL; i++) { s.setInt(1, i); s.executeUpdate(); if (i % chunk == 0) c.commit(); } }
            if (round == 1) say("%,6d건씩   %4.1f초   꺼지면 다시 할 일 많아야 %,6d건", chunk, (System.nanoTime() - t) / 1e9, chunk);
        }
    }
}

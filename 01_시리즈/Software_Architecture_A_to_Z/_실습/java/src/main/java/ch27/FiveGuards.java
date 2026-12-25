package ch27;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 같은 대여를 스무 명이 저마다 다른 사건 번호로 동시에 닫아요. 막는 방법만 바꿔요. PostgreSQL. */
public class FiveGuards {
    static final int N = 20;
    interface Guard { String close(Connection db, String event) throws Exception; }
    static final AtomicInteger retried = new AtomicInteger();

    //#region naive
    /** 읽고, 따지고, 저장해요. 막는 것이 없어요. */
    static String naive(Connection db, String event) {
        if (one(db, "SELECT event IS NOT NULL FROM rental").equals("t"))
            return "이미";
        nap(5);                                      // 따지는 시간
        write(db, "UPDATE rental SET event = ?", event);
        write(db, "INSERT INTO outbox VALUES(?)", event);
        return "내가 닫음";
    }
    //#endregion
    //#region conditional
    /** 조건부 저장: 아직 안 닫혔을 때만 한 문장으로 바꿔요. */
    static String conditional(Connection db, String event) {
        int n = write(db, "UPDATE rental SET event = ?"
                + " WHERE event IS NULL", event);
        if (n == 0) return "이미";
        write(db, "INSERT INTO outbox VALUES(?)", event);
        return "내가 닫음";
    }
    //#endregion
    //#region pessimistic
    /** 비관 잠금: 먼저 잠그고 읽어요. 앞사람이 끝날 때까지 기다려요. */
    static String pessimistic(Connection db, String event) {
        String old = one(db, "SELECT coalesce(event, '') FROM rental"
                + " FOR UPDATE");
        if (!old.isEmpty()) return "이미";
        nap(5);
        write(db, "UPDATE rental SET event = ?", event);
        write(db, "INSERT INTO outbox VALUES(?)", event);
        return "내가 닫음";
    }
    //#endregion
    //#region optimistic
    /** 낙관 잠금: 읽은 행 버전이 그대로일 때만 저장해요. */
    static String optimistic(Connection db, String event) {
        var seen = one(db, "SELECT version || ':' || coalesce(event, '')"
                + " FROM rental").split(":", 2);
        if (!seen[1].isEmpty()) return "이미";
        nap(5);
        int n = write(db, "UPDATE rental SET event = ?, version = version + 1"
                + " WHERE version = ?", event, Long.parseLong(seen[0]));
        if (n == 0) return "다시";                   // 누가 먼저 바꿨어요
        write(db, "INSERT INTO outbox VALUES(?)", event);
        return "내가 닫음";
    }
    //#endregion
    /** 유일 제약: 막는 코드 없이 저장하고, 대여마다 한 건이라는 약속을 DB가 지켜요. */
    static String unique(Connection db, String event) {
        if (one(db, "SELECT event IS NOT NULL FROM rental").equals("t"))
            return "이미";
        nap(5);
        write(db, "INSERT INTO closing VALUES('R1', ?)", event); write(db, "UPDATE rental SET event = ?", event); write(db, "INSERT INTO outbox VALUES(?)", event);
        return "내가 닫음";
    }

    public static void main(String[] args) throws Exception {
        int[] w = {18, 18, 12, 12, 12}; row(w, "막는 방법", "\"내가 닫음\"", "보낼 일", "다시 함", "걸린 시간");
        var guards = new LinkedHashMap<String, Guard>(); guards.put("없음", FiveGuards::naive); guards.put("조건부 저장", FiveGuards::conditional); guards.put("비관 잠금", FiveGuards::pessimistic); guards.put("낙관 잠금", FiveGuards::optimistic); guards.put("유일 제약", FiveGuards::unique);
        for (var g : guards.entrySet()) {
            try (var db = pg()) { sql(db, "DROP TABLE IF EXISTS rental, outbox, closing", "CREATE TABLE rental(event text, version bigint)", "CREATE TABLE outbox(event text)", "CREATE TABLE closing(rental text PRIMARY KEY, event text)", "INSERT INTO rental VALUES(NULL, 0)"); }
            retried.set(0); var won = new AtomicInteger(); var conns = new ArrayList<Connection>(); for (int i = 0; i < N; i++) { var c = pg(); c.setAutoCommit(false); conns.add(c); }
            var gate = new CyclicBarrier(N + 1); var threads = new ArrayList<Thread>();
            for (int i = 0; i < N; i++) { var c = conns.get(i); String event = "E" + i; threads.add(Thread.ofPlatform().start(() -> { try { gate.await(); if (untilDone(c, g.getValue(), event).equals("내가 닫음")) won.incrementAndGet(); } catch (Exception e) { throw new IllegalStateException(e); } })); }
            gate.await(); long t = System.nanoTime(); for (var x : threads) x.join(); long ms = (System.nanoTime() - t) / 1_000_000; for (var c : conns) c.close();
            try (var db = pg()) { row(w, g.getKey(), won + "명", one(db, "SELECT count(*) FROM outbox") + "건", retried + "번", ms + "ms"); }
        }
    }
    /** 트랜잭션 하나로 해 보고, 졌으면 새 트랜잭션에서 처음부터 다시 읽어요. */
    static String untilDone(Connection db, Guard g, String event) throws Exception {
        while (true) {
            String r; try { r = g.close(db, event); } catch (Sql e) { if (!e.state.equals("23505")) throw e; r = "다시"; }
            if (!r.equals("다시")) { db.commit(); return r; }
            db.rollback(); retried.incrementAndGet();
        }
    }
}

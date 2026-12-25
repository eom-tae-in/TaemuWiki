package ch13;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** 회원 하나에 대여, 자전거, 지갑을 다 묶은 판과 셋으로 나눈 판에 같은 일을 동시에 시켜요. PostgreSQL. */
public class OneBig {
    static final int EACH = 60;

    //#region save
    /** 읽은 판(version)이 그대로일 때만 저장해요. 바뀌었으면 처음부터 다시. */
    static int saveUntilDone(Connection db, String table, String column) {
        for (int again = 0; ; again++) {
            long version = Long.parseLong(one(db, "SELECT version FROM " + table));
            nap(2);                                  // 규칙을 따지는 시간
            int saved = write(db, "UPDATE " + table + " SET version = version + 1, "
                    + column + " = " + column + " + 1 WHERE version = ?", version);
            if (saved == 1) return again;            // 몇 번 다시 했는지
        }
    }
    //#endregion

    public static void main(String[] args) throws Exception {
        try (var db = pg()) {
            sql(db, "DROP TABLE IF EXISTS member_all, rental, bike, wallet",
                    "CREATE TABLE member_all(version bigint, rental int, bike int, wallet int)", "INSERT INTO member_all VALUES(0,0,0,0)",
                    "CREATE TABLE rental(version bigint, rental int)", "INSERT INTO rental VALUES(0,0)", "CREATE TABLE bike(version bigint, bike int)", "INSERT INTO bike VALUES(0,0)", "CREATE TABLE wallet(version bigint, wallet int)", "INSERT INTO wallet VALUES(0,0)");
        }
        String[][] jobs = {{"rental", "대여 늘리기"}, {"bike", "자전거 위치 신호"}, {"wallet", "포인트 쓰기"}};
        int[] w = {28, 22, 16};
        row(w, "동시에 세 가지 일, 60번씩", "다시 한 횟수", "걸린 시간", "저장된 합계");
        for (boolean big : new boolean[]{true, false}) {
            var redo = new AtomicInteger(); var go = new CountDownLatch(1); var threads = new java.util.ArrayList<Thread>();
            for (var j : jobs) threads.add(Thread.ofPlatform().start(() -> { try (var db = pg()) { go.await(); for (int i = 0; i < EACH; i++) redo.addAndGet(saveUntilDone(db, big ? "member_all" : j[0], j[0])); } catch (Exception e) { throw new IllegalStateException(e); } }));
            long t = System.nanoTime(); go.countDown(); for (var x : threads) x.join(); long ms = (System.nanoTime() - t) / 1_000_000;
            try (var db = pg()) {
                String sum = one(db, big ? "SELECT rental + bike + wallet FROM member_all" : "SELECT (SELECT rental FROM rental) + (SELECT bike FROM bike) + (SELECT wallet FROM wallet)");
                row(w, big ? "한 묶음" : "셋으로 나눔", redo.get() + "번", ms + "ms", sum + " / " + EACH * 3);
            }
        }
    }
}

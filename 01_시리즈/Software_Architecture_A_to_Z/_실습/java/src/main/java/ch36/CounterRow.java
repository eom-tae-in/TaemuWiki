package ch36;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.concurrent.*;

/** 지역별 반납 수를 어디서 세나요? 창구 여덟이 반납 400건을 저장해요. 저장마다 뒤에 5ms짜리 일이 더 있어요. PostgreSQL. */
public class CounterRow {
    //#region ways
    /** 반납과 같은 트랜잭션에서 요약 줄을 고쳐요. */
    static void together(Connection db, int id) throws Exception {
        sql(db, "INSERT INTO closed VALUES(" + id + ")",
                "UPDATE summary SET n = n + 1 WHERE tenant = 'A'");
        restOfWork();                     // 커밋할 때까지 요약 줄을 쥐어요
        db.commit();
    }
    /** 반납만 저장해요. 세는 일은 뒤에서 따로 해요. */
    static void later(Connection db, int id) throws Exception {
        sql(db, "INSERT INTO closed VALUES(" + id + ")");
        restOfWork();
        db.commit();
    }
    //#endregion
    static void restOfWork() { nap(5); }
    static volatile boolean writing;

    public static void main(String[] args) throws Exception {
        int[] w = {24, 18, 22}; row(w, "세는 방법", "400건 저장 시간", "저장이 끝난 순간", "화면이 맞은 때");
        for (String way : new String[]{"같은 트랜잭션에서 +1", "뒤에서 0.1초마다"}) {
            boolean same = way.startsWith("같은");
            try (var db = pg()) { sql(db, "DROP TABLE IF EXISTS closed, summary", "CREATE TABLE closed(id int PRIMARY KEY)", "CREATE TABLE summary(tenant text PRIMARY KEY, n int)", "INSERT INTO summary VALUES('A', 0)"); }
            writing = true; var fixed = new CompletableFuture<Long>();
            if (!same) Thread.ofPlatform().start(() -> { try (var db = pg()) { while (true) { boolean last = !writing; nap(100); sql(db, "UPDATE summary SET n = (SELECT count(*) FROM closed) WHERE tenant = 'A'"); if (last || one(db, "SELECT n FROM summary").equals("400")) { fixed.complete(System.nanoTime()); return; } } } catch (Exception e) { fixed.completeExceptionally(e); } });
            var ready = new CountDownLatch(8); var go = new CountDownLatch(1); var pool = Executors.newFixedThreadPool(8);
            for (int k = 0; k < 8; k++) { int base = k * 50; pool.submit(() -> { try (var db = pg()) { db.setAutoCommit(false); ready.countDown(); go.await(); for (int i = 0; i < 50; i++) if (same) together(db, base + i); else later(db, base + i); } return null; }); }
            ready.await(); long t0 = System.nanoTime(); go.countDown(); pool.shutdown(); pool.awaitTermination(60, TimeUnit.SECONDS); long t1 = System.nanoTime();
            String seen; try (var db = pg()) { seen = one(db, "SELECT n FROM summary"); } writing = false;
            row(w, way, "%.1f초".formatted((t1 - t0) / 1e9), seen + "건", same ? "바로" : "0.2초 안: " + (fixed.get() - t1 < 200_000_000 ? "예" : "아니요"));
        }
        try (var db = pg()) { sql(db, "DROP TABLE closed, summary"); }
    }
}

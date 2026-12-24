package moduta;

import static moduta.Db.*;

import java.util.*;
import java.util.concurrent.*;

/** "마지막으로 보낸 번호보다 큰 것"만 찾으면, 늦게 커밋된 작은 번호를 영영 놓쳐요. */
class LateRow {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.jdbc.sql("DROP TABLE IF EXISTS numbered_outbox").update();
            db.jdbc.sql("CREATE TABLE numbered_outbox (seq_no BIGINT " + (db.name.equals("mysql") ? "AUTO_INCREMENT" : "GENERATED ALWAYS AS IDENTITY") + " PRIMARY KEY, ride_id VARCHAR(24) NOT NULL, sent_at TIMESTAMP(6) NULL)").update();
            var wrote = new CountDownLatch(1); var commit = new CountDownLatch(1);
            long last = 0; var byNumber = new ArrayList<String>();
            try (var pool = Executors.newSingleThreadExecutor()) {
                var slow = pool.submit(() -> db.tx.executeWithoutResult(s -> { add(db, "R1"); wrote.countDown(); try { commit.await(); } catch (InterruptedException e) { throw new IllegalStateException(e); } }));      // 번호 1을 받고 커밋이 늦음
                wrote.await(); add(db, "R2");                                                   // 번호 2가 먼저 커밋됨
                last = read(db, last, byNumber); commit.countDown(); slow.get();
            }
            read(db, last, byNumber);
            say("번호로 이어 읽기: 보낸 것 %s, 놓친 것 %s", byNumber, db.jdbc.sql("SELECT ride_id FROM numbered_outbox").query(String.class).list().stream().filter(r -> !byNumber.contains(r)).toList());
            say("안 보낸 표시로 찾기: 찾은 것 %s", db.jdbc.sql("SELECT ride_id FROM numbered_outbox WHERE sent_at IS NULL ORDER BY seq_no").query(String.class).list());
            must(byNumber.equals(List.of("R2")), "R1을 놓쳐야 해요");
        });
    }
    static void add(Db db, String ride) { db.jdbc.sql("INSERT INTO numbered_outbox (ride_id) VALUES (?)").param(ride).update(); }
    static long read(Db db, long last, List<String> sent) {
        // #region after
        var rows = db.jdbc.sql("""
                SELECT seq_no, ride_id FROM numbered_outbox
                WHERE seq_no > ? ORDER BY seq_no
                """).param(last).query().listOfRows();
        // #endregion
        for (var r : rows) { sent.add((String) r.get("ride_id")); last = ((Number) r.get("seq_no")).longValue(); }
        return last;
    }
}

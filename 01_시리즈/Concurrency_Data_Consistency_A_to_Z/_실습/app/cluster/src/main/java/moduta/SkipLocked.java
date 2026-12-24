package moduta;

import static moduta.Db.*;

import java.util.*;
import java.util.concurrent.*;

/** 작업자 셋이 할 일 30개를 나눠요. 다른 작업자가 잠근 행을 건너뛰면 기다리지 않아요. */
class SkipLocked {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (String wait : new String[]{"FOR UPDATE", "FOR UPDATE SKIP LOCKED"}) {
                prepare(db); var share = new ConcurrentHashMap<String, Integer>(); long start = System.nanoTime();
                try (var pool = Executors.newFixedThreadPool(3)) {
                    var all = new ArrayList<Future<?>>();
                    for (String who : List.of("A", "B", "C")) all.add(pool.submit(() -> { while (work(db, who, wait, false)) share.merge(who, 1, Integer::sum); }));
                    for (var f : all) f.get();
                }
                double sec = (System.nanoTime() - start) / 1e9;
                say("%s: 묶음 처리 %d번, 두 번 처리한 일 %d개, %.1f초", wait, share.values().stream().mapToInt(i -> i).sum(), db.count("todo WHERE done_count > 1"), sec);
                must(db.count("todo WHERE done_count = 1") == 30, "모두 한 번씩");
            }
            prepare(db);
            try { work(db, "A", "FOR UPDATE SKIP LOCKED", true); } catch (IllegalStateException e) { say("5개를 맡은 작업자가 죽음: 끝난 일 %d개", db.count("todo WHERE done_count > 0")); }
            while (work(db, "B", "FOR UPDATE SKIP LOCKED", false)) { }
            say("남은 작업자가 이어서: 끝난 일 %d개", db.count("todo WHERE done_count = 1")); must(db.count("todo WHERE done_count = 1") == 30, "모두");
        });
    }
    static void prepare(Db db) {
        db.jdbc.sql("DROP TABLE IF EXISTS todo").update(); db.jdbc.sql("CREATE TABLE todo (todo_id INTEGER PRIMARY KEY, done_count INTEGER NOT NULL)").update();
        for (int i = 1; i <= 30; i++) db.jdbc.sql("INSERT INTO todo VALUES (?, 0)").param(i).update();
    }
    static boolean work(Db db, String who, String lock, boolean die) {
        return Boolean.TRUE.equals(db.tx.execute(s -> {
            // #region take5
            List<Integer> mine = db.jdbc.sql("""
                    SELECT todo_id FROM todo WHERE done_count = 0
                    ORDER BY todo_id LIMIT 5
                    """ + lock).query(Integer.class).list();
            // #endregion
            if (mine.isEmpty()) return false;
            try { Thread.sleep(200); } catch (InterruptedException e) { throw new IllegalStateException(e); }                     // 묶음 하나에 0.2초
            for (int id : mine) db.jdbc.sql("UPDATE todo SET done_count = done_count + 1 WHERE todo_id = ?").param(id).update();
            if (die) throw new IllegalStateException("죽음");
            return true;
        }));
    }
}

package ch43;

import static lab.Lab.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 검색 표를 새 모양으로 다시 만드는 동안에도 이름이 바뀌어요. 바꿔 끼운 뒤 원본과 다른 줄을 세요. */
public class Swap {
    static void run(String name, boolean both, boolean version) throws Exception {
        try (var c = open()) {
            script(c, "DROP TABLE IF EXISTS station, find_old, find_new; CREATE TABLE station AS SELECT i AS id, '대여소 ' || i AS name, 1 AS version FROM generate_series(1, 20000) i; ALTER TABLE station ADD PRIMARY KEY (id);"
                + "CREATE TABLE find_old AS SELECT * FROM station; ALTER TABLE find_old ADD PRIMARY KEY (id); CREATE TABLE find_new (LIKE find_old INCLUDING ALL)");
            var go = new AtomicBoolean(true); var changes = new AtomicInteger();
            var editor = CompletableFuture.runAsync(() -> { try (var e = open()) { var r = new Random(43); while (go.get()) {
                int id = 1 + r.nextInt(20000); var now = rows(e, "UPDATE station SET name = '새 이름 ' || version, version = version + 1 WHERE id = ? RETURNING name || '|' || version", id).getFirst().split("\\|"); int v = Integer.parseInt(now[1]);
                write(e, "UPDATE find_old SET name = ?, version = ? WHERE id = ? AND version < ?", now[0], v, id, v);                  // 지금 쓰는 표
                // #region both
                if (both) write(e, "INSERT INTO find_new VALUES (?, ?, ?)"             // 새 표에도 함께
                    + " ON CONFLICT (id) DO UPDATE SET name = excluded.name,"
                    + " version = excluded.version WHERE find_new.version < excluded.version",
                    id, now[0], v);
                // #endregion
                changes.incrementAndGet();
            } } catch (Exception x) { throw new RuntimeException(x); } });
            Thread.sleep(200);
            for (int from = 1; from <= 20000; from += 500) {                                                                    // 옛것을 500줄씩 읽어 새 표로
                var part = new ArrayList<Object[]>(); try (var s = c.createStatement(); var q = s.executeQuery("SELECT id, name, version FROM station WHERE id BETWEEN " + from + " AND " + (from + 499))) { while (q.next()) part.add(new Object[] {q.getInt(1), q.getString(2), q.getInt(3)}); }
                Thread.sleep(15);                                                                                                // 글자를 자르고 색인을 만드는 시간
                String put = "INSERT INTO find_new VALUES (?, ?, ?) ON CONFLICT (id) DO UPDATE SET name = excluded.name, version = excluded.version" + (version ? " WHERE find_new.version < excluded.version" : "");
                c.setAutoCommit(false); try (var p = c.prepareStatement(put)) { for (var o : part) { for (int i = 0; i < 3; i++) p.setObject(i + 1, o[i]); p.addBatch(); } p.executeBatch(); } c.commit(); c.setAutoCommit(true);
            }
            go.set(false); editor.join();
            // #region swap
            script(c, "BEGIN;"
                + " ALTER TABLE find_old RENAME TO find_before;"          // 바로 안 지워요. 되돌릴 길이에요
                + " ALTER TABLE find_new RENAME TO find_old;"
                + " COMMIT");
            // #endregion
            say("%s그사이 바뀐 것 %,6d번   원본과 다른 줄 %,5d개", pad(name, 30), changes.get(), (long) one(c, "SELECT count(*) FROM station s LEFT JOIN find_old f USING (id) WHERE f.name IS DISTINCT FROM s.name")); script(c, "DROP TABLE find_before");
        }
    }
    public static void main(String[] a) throws Exception { run("옮겨 담고 바꾸기", false, false); run("새 표에도 함께 쓰기", true, false); run("함께 쓰고 판 번호 견주기", true, true); }
}

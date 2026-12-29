package ch31;

import static lab.Lab.*;

/** 잔액은 저장한 값일까요, 원장을 더한 값일까요? 한 사람의 원장 10만 줄로 견줘요. */
public class Ledger {
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS entries, wallet, snapshot;
                CREATE TABLE entries(id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, user_id text, points int, reason text, fixes bigint);
                CREATE TABLE wallet(user_id text PRIMARY KEY, points int);
                INSERT INTO entries(user_id, points, reason) SELECT 'U1', 200, 'RETURN' FROM generate_series(1, 100000);
                INSERT INTO entries(user_id, points, reason, fixes) VALUES ('U1', -200, 'FIX', 77);
                INSERT INTO wallet SELECT user_id, sum(points) FROM entries GROUP BY 1;
                CREATE TABLE snapshot AS SELECT user_id, sum(points)::bigint AS points, max(id) AS up_to FROM entries GROUP BY 1;
                INSERT INTO entries(user_id, points, reason) SELECT 'U1', 200, 'RETURN' FROM generate_series(1, 50)""");
            write(c, "UPDATE wallet SET points = points + 50 * 200"); write(c, "UPDATE wallet SET points = points + 1000");       // 누군가 원장 없이 잔액을 고쳤어요
            script(c, "VACUUM ANALYZE entries");
            say("저장한 잔액 %,d점, 원장의 합 %,d점", (int) one(c, "SELECT points FROM wallet"), (long) one(c, "SELECT sum(points) FROM entries WHERE user_id = 'U1'"));
            // #region snapshot
            String all = "SELECT sum(points) FROM entries WHERE user_id = 'U1'";
            String fromPhoto = """
                SELECT s.points + coalesce((SELECT sum(e.points) FROM entries e
                          WHERE e.user_id = 'U1' AND e.id > s.up_to), 0)
                  FROM snapshot s WHERE s.user_id = 'U1'""";
            // #endregion
            Plan p = plan(c, all), q = plan(c, fromPhoto);
            say("처음부터 더하기        %,5d쪽 %6.2fms", p.pages(), p.ms()); say("사진 뒤의 것만 더하기    %,5d쪽 %6.2fms   합 %,d점", q.pages(), q.ms(), ((Number) one(c, fromPhoto)).longValue());
        }
    }
}

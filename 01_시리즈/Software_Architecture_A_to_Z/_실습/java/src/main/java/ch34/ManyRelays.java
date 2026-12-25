package ch34;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** 전달기 넷이 같은 표를 훑어요. 대여 20건마다 반납됨과 정정됨이 차례로 있어요. PostgreSQL. */
public class ManyRelays {
    //#region pick
    static final String NAIVE = """
            SELECT id, rental_id, kind FROM outbox
            WHERE NOT sent ORDER BY id LIMIT 1""";

    /** 남이 쥔 줄은 건너뛰어요. */
    static final String SKIP = NAIVE + " FOR UPDATE SKIP LOCKED";

    /** 같은 대여의 앞선 일이 남았으면 고르지 않아요. */
    static final String IN_ORDER = """
            SELECT id, rental_id, kind FROM outbox o
            WHERE NOT sent AND NOT EXISTS (
                SELECT 1 FROM outbox p WHERE NOT p.sent
                AND p.rental_id = o.rental_id AND p.id < o.id)
            ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED""";
    //#endregion
    static final List<String> arrived = Collections.synchronizedList(new ArrayList<>());

    //#region work
    static boolean oneRound(Connection db, String pick) throws Exception {
        var got = rows(db, pick);
        if (got.isEmpty()) { db.commit(); return left(db) > 0; }
        String[] m = got.getFirst().split(" \\| ");
        send(m[1], m[2]);                            // 고르고 보내는 동안 줄을 쥐어요
        write(db, "UPDATE outbox SET sent = true WHERE id = " + m[0]);
        db.commit(); return true;
    }
    //#endregion
    static int left(Connection db) throws Exception { int n = Integer.parseInt(one(db, "SELECT count(*) FROM outbox WHERE NOT sent")); db.commit(); return n; }
    static void send(String rental, String kind) { nap(kind.equals("반납됨") ? 8 : 2); arrived.add(rental + " " + kind); }

    public static void main(String[] args) throws Exception {
        int[] w = {30, 14, 16, 20}; row(w, "고르는 방법", "보낸 횟수", "두 번 이상 감", "정정이 먼저 도착");
        String[][] ways = {{"그냥 조회", NAIVE}, {"SKIP LOCKED", SKIP}, {"SKIP LOCKED + 대여별 순서", IN_ORDER}};
        for (var way : ways) {
            try (var db = pg()) { sql(db, "DROP TABLE IF EXISTS outbox", "CREATE TABLE outbox(id bigserial PRIMARY KEY, rental_id text, kind text, sent boolean DEFAULT false)"); for (int i = 1; i <= 20; i++) sql(db, "INSERT INTO outbox(rental_id, kind) VALUES('R" + i + "', '반납됨'), ('R" + i + "', '정정됨')"); }
            arrived.clear(); var pool = Executors.newFixedThreadPool(4);
            for (int k = 0; k < 4; k++) pool.submit(() -> { try (var db = pg()) { db.setAutoCommit(false); while (oneRound(db, way[1])) { } } return null; });
            pool.shutdown(); pool.awaitTermination(60, TimeUnit.SECONDS);
            var count = new HashMap<String, Integer>(); arrived.forEach(a -> count.merge(a, 1, Integer::sum)); int flipped = 0;
            for (int i = 1; i <= 20; i++) if (arrived.indexOf("R" + i + " 정정됨") < arrived.indexOf("R" + i + " 반납됨")) flipped++;
            row(w, way[0], arrived.size() + "번", count.values().stream().filter(n -> n > 1).count() + "건", flipped + "건");
        }
        try (var db = pg()) { sql(db, "DROP TABLE outbox"); }
    }
}

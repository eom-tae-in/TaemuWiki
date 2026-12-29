package ch43;

import static lab.Lab.*;
import java.sql.*;
import java.util.*;

/** 대여소 소식을 즐겨찾기한 사람에게 보여 줘요. 쓸 때 나누기, 읽을 때 모으기, 섞기를 같은 자료로 재요. */
public class Feed {
    static final int PEOPLE = 100_000, STATIONS = 2_000;              // S1은 9만 명, 나머지는 저마다 200명쯤이 즐겨찾기
    static double time(Work w) throws Exception { long t = System.nanoTime(); w.go(); return (System.nanoTime() - t) / 1e6; }
    interface Work { void go() throws Exception; }
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, "SET max_parallel_workers_per_gather = 0; SET jit = off; DROP TABLE IF EXISTS follow, post, inbox; CREATE TABLE follow (user_id int, station int, PRIMARY KEY (user_id, station)); CREATE TABLE post (id bigserial PRIMARY KEY, station int, body text); CREATE TABLE inbox (user_id int, post_id bigint, PRIMARY KEY (user_id, post_id));"
                + "INSERT INTO follow SELECT u, 1 FROM generate_series(1, 90000) u; INSERT INTO follow SELECT u, 2 + (u * 31 + k * 487) % 1999 FROM generate_series(1, 100000) u, generate_series(1, 4) k ON CONFLICT DO NOTHING; INSERT INTO follow SELECT 200000 + u, s FROM generate_series(1, 200) u, generate_series(2, 201) s; INSERT INTO follow SELECT 300000 + u, s FROM generate_series(1, 200) u, generate_series(2, 1001) s; INSERT INTO follow SELECT v, 1 FROM generate_series(200001, 200200) v UNION ALL SELECT v, 1 FROM generate_series(300001, 300200) v; CREATE INDEX ON follow (station);"
                + "INSERT INTO post (station, body) SELECT 1 + i % 2000, '소식 ' || i FROM generate_series(1, 40000) i; CREATE INDEX ON post (station, id); INSERT INTO inbox SELECT f.user_id, p.id FROM post p JOIN follow f USING (station) WHERE p.id > 36000 AND p.station <> 1");
            for (var t : List.of("follow", "post", "inbox")) script(c, "VACUUM ANALYZE " + t);
            // #region ways
            String share = "INSERT INTO inbox SELECT user_id, ? FROM follow WHERE station = ?";
            String gather = "SELECT p.id FROM follow f JOIN LATERAL (SELECT id FROM post"
                + " WHERE station = f.station ORDER BY id DESC LIMIT 20) p ON true"
                + " WHERE f.user_id = ? ORDER BY p.id DESC LIMIT 20";
            String shared = "SELECT post_id FROM inbox WHERE user_id = ?"
                + " ORDER BY post_id DESC LIMIT 20";
            String mixed = "(" + shared + ") UNION ALL (SELECT id FROM post WHERE station = 1"
                + " AND EXISTS (SELECT 1 FROM follow WHERE user_id = ? AND station = 1)"
                + " ORDER BY id DESC LIMIT 20) ORDER BY 1 DESC LIMIT 20";     // 인기 대여소만 읽을 때
            // #endregion
            write(c, share, 900_001L, 77); double ts = time(() -> write(c, share, 900_002L, 78)); long small = one(c, "SELECT count(*) FROM inbox WHERE post_id = 900002");
            double tb = time(() -> write(c, share, 900_003L, 1)); long big = one(c, "SELECT count(*) FROM inbox WHERE post_id = 900003"); script(c, "VACUUM ANALYZE inbox");
            say("[소식 하나를 쓸 때]"); say("보통 대여소      %,6d줄 %,6.0fms", small, ts); say("인기 대여소      %,6d줄 %,6.0fms, 표가 %.1fMB 늘어요", big, tb, big * (double) (long) one(c, "SELECT pg_total_relation_size('inbox') * 1000 / (SELECT count(*) FROM inbox)") / 1e9);
            say("[첫 화면 스무 개를 읽을 때, p50]"); say("즐겨찾기한 곳       나눠 둔 것    그때 모으기    인기만 그때"); var random = new Random(43);
            for (int[] who : new int[][] {{5, 1, 90_000}, {201, 200_001, 200}, {1001, 300_001, 200}}) {
                var r1 = new ArrayList<Double>(); var r2 = new ArrayList<Double>(); var r3 = new ArrayList<Double>();
                for (int i = 0; i < 230; i++) { int u = who[1] + random.nextInt(who[2]); double x = time(() -> rows(c, shared, u)), y = time(() -> rows(c, gather, u)), z = time(() -> rows(c, mixed, u, u)); if (i >= 30) { r1.add(x); r2.add(y); r3.add(z); } }
                say("%,5d곳          %7.2fms     %7.2fms     %7.2fms", who[0], percentile(r1, 50), percentile(r2, 50), percentile(r3, 50));
            }
        }
    }
}

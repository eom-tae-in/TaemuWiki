package ch43;

import static lab.Lab.*;
import java.sql.*;
import java.util.*;

/** 장소 이름 20만 개에서 가운데 글자로 찾기. 표를 모두 읽기, 세 글자 조각(pg_trgm), 우리가 만든 두 글자 조각을 견줘요. */
public class Words {
    // #region grams
    /** "시청역 3번" → 시청, 청역, 역3, 3번. 빈칸은 빼요 */
    static final String GRAMS = """
        CREATE OR REPLACE FUNCTION grams(t text) RETURNS text[] LANGUAGE sql IMMUTABLE AS $$
          SELECT coalesce(array_agg(DISTINCT substr(s, i, 2)), '{}')
          FROM (SELECT replace(t, ' ', '') AS s) x, generate_series(1, length(s) - 1) AS i
        $$""";
    // #endregion
    static String find(Connection c, String sql) throws SQLException {
        var ms = new ArrayList<Double>(); long found = 0; for (int i = 0; i < 7; i++) { long t = System.nanoTime(); found = one(c, sql); if (i > 1) ms.add((System.nanoTime() - t) / 1e6); }
        var plan = String.join(" ", rows(c, "EXPLAIN " + sql)); return "%6.1fms %,5d곳 %s".formatted(percentile(ms, 50), found, plan.contains("Bitmap Index Scan") || plan.contains("Index Scan") ? "색인" : "모두 읽음");
    }
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, "SET max_parallel_workers_per_gather = 0; SET jit = off; CREATE EXTENSION IF NOT EXISTS pg_trgm; DROP TABLE IF EXISTS place; " + GRAMS + """
                ; CREATE TABLE place AS SELECT i AS id, (ARRAY['가람','나루','다온','라온','마루','바다','사랑','아람','자람','차오름','시청','하늘'])[1 + (i * 7919::bigint) % 12] || (ARRAY['역','공원','시장','초등학교','도서관','우체국','체육관','사거리'])[1 + (i / 12) % 8] || ' ' || (i * 31::bigint) % 997 || '번 출구' AS name FROM generate_series(1, 200000) i;
                UPDATE place SET name = '한빛청사 앞' WHERE id % 40000 = 0; ANALYZE place""");
            say("찾는 말    모두 읽기                 세 글자 조각(pg_trgm)     두 글자 조각(우리 것)");
            var like = new ArrayList<String>(); String[] words = {"청사", "한빛청", "시청역"};
            for (String w : words) like.add(find(c, "SELECT count(*) FROM place WHERE name LIKE '%" + w + "%'"));
            long t = System.nanoTime(); script(c, "CREATE INDEX place_trgm ON place USING gin (name gin_trgm_ops)"); double tri = (System.nanoTime() - t) / 1e9;
            var three = new ArrayList<String>(); for (String w : words) three.add(find(c, "SELECT count(*) FROM place WHERE name LIKE '%" + w + "%'"));
            String size3 = one(c, "SELECT pg_size_pretty(pg_relation_size('place_trgm'))"); script(c, "DROP INDEX place_trgm");       // 하나씩만 두고 재요
            t = System.nanoTime(); script(c, "CREATE INDEX place_grams ON place USING gin (grams(name)); ANALYZE place"); double two = (System.nanoTime() - t) / 1e9;
            for (int i = 0; i < words.length; i++) { String w = words[i];
                // #region ask
                String sql = "SELECT count(*) FROM place"
                    + " WHERE grams(name) @> grams('" + w + "')"        // 조각을 모두 가진 것만 추리고
                    + " AND name LIKE '%" + w + "%'";                     // 정말 이어져 있는지 확인
                // #endregion
                say("%s%s%s%s", pad(w, 9), pad(like.get(i), 26), pad(three.get(i), 26), find(c, sql)); }
            say(""); say("표 %s, 세 글자 색인 %s(%.1f초), 두 글자 색인 %s(%.1f초)", one(c, "SELECT pg_size_pretty(pg_relation_size('place'))"), size3, tri, one(c, "SELECT pg_size_pretty(pg_relation_size('place_grams'))"), two);
            say("'청사'로 찾은 이름: %s", String.join(", ", rows(c, "SELECT DISTINCT split_part(name, ' ', 1) FROM place WHERE name LIKE '%청사%' ORDER BY 1")));
        }
    }
}

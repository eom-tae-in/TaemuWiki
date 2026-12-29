package ch16;

import static lab.Lab.*;

/** 성격이 다른 조회 넷을 PostgreSQL 하나에 물어봐요. 어디까지 괜찮고 어디서 힘들어지나요? */
public class OneDb {
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, """
                CREATE EXTENSION IF NOT EXISTS pg_trgm; DROP TABLE IF EXISTS places, trips, photos;
                CREATE TABLE places(id int PRIMARY KEY, name text, info jsonb);
                INSERT INTO places SELECT g, (ARRAY['한강','중앙','시청','공원','대학','시장'])[1 + g % 6] || ' ' || md5(g::text) || (ARRAY[' 정류소',' 남문',' 북문'])[1 + g % 3],
                       jsonb_build_object('opens', '06:00', 'roof', g % 2 = 0, 'tags', jsonb_build_array('tag' || g % 500)) FROM generate_series(1, 200000) g;
                CREATE TABLE trips(id bigint PRIMARY KEY, user_id int, started timestamptz, body text);
                INSERT INTO trips SELECT g, g % 5000, timestamptz '2026-12-01' + g * interval '1 second', repeat('x', 100) FROM generate_series(1, 500000) g;
                CREATE INDEX trips_mine ON trips(user_id, started DESC); ANALYZE""");
            say("%-30s %8s  %8s", "조회", "읽은 페이지", "시간");
            show("대여 하나를 번호로", plan(c, "SELECT * FROM trips WHERE id = 77777"));
            show("내 최근 대여 20건", plan(c, "SELECT * FROM trips WHERE user_id = 77 ORDER BY started DESC LIMIT 20"));
            String find = "SELECT id FROM places WHERE name LIKE '%abc12%'", tag = "SELECT id FROM places WHERE info @> '{\"tags\": [\"tag77\"]}'";
            show("이름 가운데 글자로 찾기", plan(c, find));
            script(c, "CREATE INDEX places_words ON places USING gin (name gin_trgm_ops)");
            show("  글자 조각 인덱스를 만들면", plan(c, find));
            show("모양이 자유로운 칸에서 찾기", plan(c, tag));
            script(c, "CREATE INDEX places_info ON places USING gin (info jsonb_path_ops)");
            show("  JSON 인덱스를 만들면", plan(c, tag));
            script(c, "CREATE TABLE photos(id int PRIMARY KEY, body bytea); ALTER TABLE photos ALTER body SET STORAGE EXTERNAL");
            long before = wal(c); byte[] photo = new byte[3_000_000]; new java.util.Random(1).nextBytes(photo);
            for (int i = 0; i < 20; i++) write(c, "INSERT INTO photos VALUES (?, ?)", i, photo);
            say("%n3MB 사진 20장을 DB에 넣으면: 표 %,dMB, 변경 기록(WAL) %,dMB", (Long) one(c, "SELECT pg_total_relation_size('photos') / 1000000"), (wal(c) - before) / 1_000_000);
            say("대여 50만 건의 표와 인덱스: %,dMB", (Long) one(c, "SELECT pg_total_relation_size('trips') / 1000000"));
        }
    }
    static long wal(java.sql.Connection c) throws Exception { return ((Number) one(c, "SELECT pg_wal_lsn_diff(pg_current_wal_lsn(), '0/0')")).longValue(); }
    static void show(String what, Plan p) { say("%-30s %,8d쪽  %7.2fms", what, p.pages(), p.ms()); }
}

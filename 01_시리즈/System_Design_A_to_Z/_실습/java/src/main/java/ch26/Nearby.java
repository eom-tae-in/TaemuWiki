package ch26;

import static lab.Lab.*;

/** PostGIS에 장소 20만 곳을 넣고 500m 안을 찾아요. 먼저 ./box up postgis */
public class Nearby {
    static void show(String what, Plan p) { say("%-30s %,7d쪽  %8.2fms", what, p.pages(), p.ms()); }
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, """
                CREATE EXTENSION IF NOT EXISTS postgis; DROP TABLE IF EXISTS spots, five;
                CREATE TABLE five(tenant text, id text, at geography(Point, 4326));
                INSERT INTO five VALUES ('A','S1',ST_MakePoint(127.003,37.500)), ('A','S2',ST_MakePoint(127.005,37.504)), ('A','S3',ST_MakePoint(127.000,37.504)),
                                        ('A','S4',ST_MakePoint(127.000,37.508)), ('B','S1',ST_MakePoint(127.000,37.500));
                CREATE TABLE spots(id int PRIMARY KEY, tenant text, at geography(Point, 4326), pad text);
                SELECT setseed(0.26); INSERT INTO spots SELECT g, 'A', ST_MakePoint(126.8 + random() * 0.4, 37.4 + random() * 0.3), repeat('x', 80) FROM generate_series(1, 200000) g; ANALYZE spots""");
            // #region five
            for (var row : rows(c, """
                    SELECT id, round(ST_Distance(at, me)::numeric, 1) AS ellipsoid,
                               round(ST_Distance(at, me, false)::numeric, 1) AS sphere
                      FROM five, (SELECT ST_MakePoint(127.000, 37.500)::geography AS me) here
                     WHERE tenant = 'A' AND ST_DWithin(at, me, 500)
                     ORDER BY at <-> me""")) say("  %s", row);
            // #endregion
            String me = "ST_MakePoint(127.000, 37.500)::geography";
            say("");
            show("모두 거리 재기", plan(c, "SELECT count(*) FROM spots WHERE ST_Distance(at, " + me + ") <= 500"));
            script(c, "CREATE INDEX spots_place ON spots USING gist (at)"); script(c, "VACUUM ANALYZE spots");
            show("인덱스가 있어도 거리로 물으면", plan(c, "SELECT count(*) FROM spots WHERE ST_Distance(at, " + me + ") <= 500"));
            show("인덱스로 500m 안", plan(c, "SELECT count(*) FROM spots WHERE ST_DWithin(at, " + me + ", 500)"));
            show("인덱스로 가까운 순 20곳", plan(c, "SELECT id FROM spots ORDER BY at <-> " + me + " LIMIT 20"));
            say("%n경도와 위도를 뒤바꾸면: ST_MakePoint(37.5, 127.0)에서 S1까지");
            try { say("  %s", (Object) one(c, "SELECT round(ST_Distance(ST_MakePoint(37.5, 127.0)::geography, at) / 1000) || 'km' FROM five WHERE tenant = 'A' AND id = 'S1'")); } catch (java.sql.SQLException e) { say("  오류: %s", e.getMessage().lines().findFirst().orElse("")); }
            say("%ngeometry로 바꿔 500을 물으면 단위가 '도'예요: %s곳이 모두 500도 안", (Object) one(c, "SELECT to_char(count(*), 'FM999,999') FROM spots WHERE ST_DWithin(at::geometry, ST_SetSRID(ST_MakePoint(127, 37.5), 4326), 500)"));
            say("0.005도를 재면: 동서로 %sm, 남북으로 %sm", (Object) one(c, "SELECT round(ST_Distance(ST_MakePoint(127, 37.5)::geography, ST_MakePoint(127.005, 37.5)::geography))::text"), one(c, "SELECT round(ST_Distance(ST_MakePoint(127, 37.5)::geography, ST_MakePoint(127, 37.505)::geography))::text"));
        }
    }
}

package ch45;

import bike.view.SharedCache;
import lab.*;

import static ch45.Street.*;
import static lab.Lab.*;

/** Redis와 원본이 저마다 되거나 말이 없을 때, 지도와 자전거 조회와 승인은 무엇을 답하나요? */
public class FourWorlds {
    static final String TILE = "1878-6345";
    public static void main(String[] args) throws Exception {
        try (var st = new Street("rd45w", "INSERT INTO bike VALUES ('A','B1','AVAILABLE',7),('A','B2','AVAILABLE',7),('A','B3','AVAILABLE',7),('A','B4','AVAILABLE',7);\nINSERT INTO rider VALUES ('A','U1');\nINSERT INTO station VALUES ('A','S0001','시청 앞',37.565,126.905,'" + TILE + "');\nINSERT INTO bike_place VALUES ('A','B1','S0001'),('A','B2','S0001'),('A','B3','S0001'),('A','B4','S0001')");
             var road = new Relay(Db.port(), 0)) {
            int port = st.server("spring.datasource.url=" + st.db.url.replaceFirst(":\\d+/", ":" + road.port() + "/") + "&connectTimeout=300&socketTimeout=300", "spring.datasource.hikari.connection-timeout=300", "spring.datasource.hikari.validation-timeout=250", "spring.datasource.hikari.connection-test-query=SELECT 1", "spring.datasource.hikari.maximum-pool-size=3");
            var cache = st.app(0).getBean(SharedCache.class);
            for (int i = 1; i <= 4; i++) cache.changed(new bike.Bike("A", "B" + i, 7, "AVAILABLE"));
            ask(port, "GET", "/A/map/counts?tiles=" + TILE, null, null, "");
            for (int w = 0; w < 4; w++) {
                boolean redis = w % 2 == 0, db = w < 2;
                if (!redis) sh("docker", "pause", st.lab.container); if (!db) road.swallowReplies(true);
                pause(db ? 1100 : 3500);                                      // 지도의 값이 오래될 만큼 기다려요
                say("Redis %s, 원본 %s", redis ? "됨" : "말이 없음", db ? "됨" : "말이 없음");
                timed("지도 수량", () -> { var s = ask(port, "GET", "/A/map/counts?tiles=" + TILE, null, null, ""); var m = java.util.regex.Pattern.compile("\"at\":(\\d+)").matcher(s.body()); return m.find() ? String.format("보여 줌, %.0f초 전 값", (System.currentTimeMillis() - Long.parseLong(m.group(1))) / 1000.0) : s.status() == 200 ? "빈칸" : s.toString(); });
                String bike = "B" + (w + 1); timed("자전거 조회", () -> look(port, "A", bike)); timed("대여 승인", () -> approve(port, "A", "U1", "k" + bike, bike));
                sh("docker", "unpause", st.lab.container); road.swallowReplies(false); road.cut(); pause(1200);
            }
            say("모두 돌아온 뒤 승인 %s건: %s", st.db.one("SELECT COUNT(*) FROM approval"), st.db.rows("SELECT bike_id FROM approval ORDER BY bike_id"));
        }
    }
    static void timed(String what, java.util.function.Supplier<Object> work) { long t = System.nanoTime(); Object said = work.get(); say("   %s %s %4d ms", pad(what, 12), pad("" + said, 26), (System.nanoTime() - t) / 1_000_000); }
}

package moduta;

import static moduta.Db.*;

/** 캐시가 옛값을 보여 줘도 승인은 한 번이에요. 5부의 승인 앱을 실제로 켜서 확인해요. */
class StaleButSafe {
    public static void main(String[] args) throws Exception {
        for (var d : Db.ALL.entrySet()) {
            System.out.println("[" + d.getValue() + "]"); var db = new Db(d.getKey());
            try (var app = new Pod(db.name); var x = new RedisLock()) {
                db.run("schema.sql"); db.run("command.sql"); var c = new BikeCache(db, x);
                say("U1이 B17을 빌림: %s", app.post("U1", "k1", "B17").status());
                x.redis.setex(c.key, 60, "7:AVAILABLE");                                   // 되살아난 옛값
                say("U2의 지도: %s", c.readAside()); var a = app.post("U2", "k2", "B17");
                say("U2가 눌러 봄: %s %s, 승인 %d건", a.status(), a.body().path("code").asString(), db.count("approval")); must(a.status() == 409 && db.count("approval") == 1, "한 건"); x.redis.del(c.key);
            }
        }
    }
}

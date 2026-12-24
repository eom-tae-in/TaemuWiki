package moduta;

import static moduta.Db.*;

import java.util.concurrent.*;

/** T19: 지운 캐시에 옛값이 다시 들어와요. 조회자 A를 "저장 직전"에 멈춰 둬요. */
class StaleCache {
    public static void main(String[] args) throws Exception {
        try (var x = new RedisLock()) {
            Db.each(db -> {
                db.run("schema.sql"); var c = new BikeCache(db, x); x.redis.del(c.key);
                race(c, c::readAside, () -> { c.hold(); c.evict(); });
                say("지우는 방법: 원본 %s, 캐시 %s, 유효기간 60초가 지나야 사라짐", c.fromDb(), x.redis.get(c.key)); must(x.redis.get(c.key).equals("7:AVAILABLE"), "옛값이 남아야 해요");
                db.run("schema.sql"); x.redis.del(c.key);
                race(c, c::readNewer, () -> { c.hold(); String now = c.fromDb(); c.saveIfNewer(BikeCache.version(now), BikeCache.state(now), 60); });
                say("번호를 견주는 방법: 원본 %s, 캐시 %s", c.fromDb(), x.redis.get(c.key)); must(x.redis.get(c.key).equals("8:HELD"), "새 값");
                x.redis.del(c.key); boolean again = c.saveIfNewer(7, "AVAILABLE", 60);
                say("캐시의 8번이 사라진 뒤 늦은 7번이 오면: %s, 캐시 %s", again ? "들어감" : "막힘", x.redis.get(c.key)); must(again, "막을 근거가 없어요");
                x.redis.del(c.key);
            });
        }
    }
    /** A가 원본을 읽고 멈춘 사이에 B가 끝내요. */
    static void race(BikeCache c, Callable<String> reader, Runnable writer) throws Exception {
        var read = new CountDownLatch(1); var go = new CountDownLatch(1);
        c.beforeSave = () -> { read.countDown(); try { go.await(); } catch (InterruptedException e) { throw new IllegalStateException(e); } };
        try (var pool = Executors.newSingleThreadExecutor()) { var a = pool.submit(reader); read.await(); writer.run(); go.countDown(); a.get(); }
        c.beforeSave = () -> { };
    }
}

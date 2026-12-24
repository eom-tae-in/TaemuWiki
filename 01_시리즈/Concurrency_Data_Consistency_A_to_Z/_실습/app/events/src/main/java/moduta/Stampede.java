package moduta;

import static moduta.Db.*;

import com.github.benmanes.caffeine.cache.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 인기 자전거의 캐시가 사라진 순간에 200명이 봐요. 원본을 몇 번 읽을까요? */
class Stampede {
    static final int PEOPLE = 200;
    public static void main(String[] args) throws Exception {
        try (var x = new RedisLock()) {
            for (String how : List.of("저마다 읽기", "서버 안에서 하나만", "서버 셋, 서버 안에서 하나만", "서버 셋, Redis 락으로 하나만")) {
                x.redis.del("page", "lock:page"); var reads = new AtomicInteger(); int servers = how.startsWith("서버 셋") ? 3 : 1;
                var local = new ArrayList<Cache<String, String>>(); for (int i = 0; i < servers; i++) local.add(Caffeine.newBuilder().build());
                var go = new CountDownLatch(1); long start;
                try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                    var all = new ArrayList<Future<?>>();
                    for (int i = 0; i < PEOPLE; i++) { var mine = local.get(i % servers); all.add(pool.submit(() -> { go.await(); return switch (how) { case "저마다 읽기" -> everyone(x, reads); case "서버 셋, Redis 락으로 하나만" -> one(mine, () -> oneOfAll(x, reads)); default -> one(mine, () -> slow(reads)); }; })); }
                    start = System.nanoTime(); go.countDown(); for (var f : all) f.get();
                }
                System.out.printf("%s: 원본을 읽은 수 %d번, 모두 답을 받기까지 %.1f초%n", how, reads.get(), (System.nanoTime() - start) / 1e9);
                must(reads.get() == switch (how) { case "저마다 읽기" -> PEOPLE; case "서버 안에서 하나만", "서버 셋, Redis 락으로 하나만" -> 1; default -> 3; }, "예상과 달라요");
            }
        }
    }
    static String slow(AtomicInteger reads) { reads.incrementAndGet(); try { Thread.sleep(300); } catch (InterruptedException e) { throw new IllegalStateException(e); } return "8:HELD"; }      // 원본 읽기 0.3초
    static String everyone(RedisLock x, AtomicInteger reads) { String hit = x.redis.get("page"); if (hit != null) return hit; String v = slow(reads); x.redis.setex("page", 60, v); return v; }
    // #region one
    /** 같은 키를 여럿이 찾으면 한 스레드만 읽고 나머지는 그 답을 기다려요. */
    static String one(Cache<String, String> local, Callable<String> load) {
        return local.get("page", key -> call(load));
    }
    // #endregion
    static String oneOfAll(RedisLock x, AtomicInteger reads) throws Exception {
        for (int i = 0; i < 100; i++) {
            String hit = x.redis.get("page"); if (hit != null) return hit;
            String me = UUID.randomUUID().toString();
            if (x.take("lock:page", me, 2000)) try { String again = x.redis.get("page"); if (again != null) return again; String v = slow(reads); x.redis.setex("page", 60, v); return v; } finally { x.free("lock:page", me); }
            Thread.sleep(30);
        }
        throw new IllegalStateException("기다리다 포기");
    }
    static String call(Callable<String> c) { try { return c.call(); } catch (Exception e) { throw new IllegalStateException(e); } }
}

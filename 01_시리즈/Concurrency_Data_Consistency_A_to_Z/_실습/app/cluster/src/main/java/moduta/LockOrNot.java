package moduta;

import static moduta.Db.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 락이 꼭 필요할까요? 승인(틀리면 안 되는 일)과 통계 계산(여러 번 해도 되는 일)을 견줘요. */
class LockOrNot {
    static final int REQUESTS = 20;
    public static void main(String[] args) throws Exception {
        try (var x = new RedisLock(); var pool = Executors.newFixedThreadPool(REQUESTS)) {
            Db.each(db -> {
                db.run("schema.sql");
                say("회원 %d명이 같은 자전거를. 락 없이 DB의 조건만: 성공 %d명", REQUESTS, together(pool, i -> rent(db)));
                db.run("schema.sql"); x.redis.del("lock:B17");
                int won = together(pool, i -> { if (i == 10) x.redis.flushall(); return x.take("lock:B17", "U" + i, 60_000) && rent(db); });
                say("락과 DB의 조건을 함께, 도중에 락이 모두 사라져도: 성공 %d명", won); must(won == 1, "DB가 지켜요");
                db.run("schema.sql"); x.redis.del("lock:B17"); var first = new CountDownLatch(1);
                int both = together(pool, i -> {                                                             // 둘만: 읽은 뒤 락이 만료돼요
                    if (i > 1) return false;
                    if (i == 1) await(first);
                    if (!x.take("lock:B17", "U" + i, 100)) return false;
                    boolean free = db.bike("B17").startsWith("AVAILABLE");
                    if (i == 0) { try { Thread.sleep(300); } catch (InterruptedException e) { throw new IllegalStateException(e); } first.countDown(); try { Thread.sleep(200); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
                    return free && db.jdbc.sql("UPDATE bike SET bike_state = 'HELD' WHERE tenant_id = 'A' AND bike_id = 'B17'").update() == 1;
                });
                say("락만 믿고 DB에는 조건 없이, 락이 먼저 끝나면: 성공 %d명", both); must(both == 2, "둘 다 성공이라고 믿어요");
            });
            System.out.println("[통계 계산, 서버 셋이 같은 때에 시작]");
            for (boolean lock : new boolean[]{false, true}) {
                x.redis.del("lock:stats"); var runs = new AtomicInteger(); var results = ConcurrentHashMap.newKeySet(); long start = System.nanoTime();
                together(pool, i -> { if (i > 2 || lock && !x.take("lock:stats", "S" + i, 60_000)) return false; runs.incrementAndGet(); results.add(heavy()); return true; });
                say("%s: 계산 %d번, 나온 답 %d가지", lock ? "락으로 하나만" : "락 없이", runs.get(), results.size()); must(runs.get() == (lock ? 1 : 3), "예상과 달라요");
            }
        }
    }
    // #region rent
    static boolean rent(Db db) {
        return db.jdbc.sql("""
                UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
                WHERE tenant_id = 'A' AND bike_id = 'B17'
                  AND bike_state = 'AVAILABLE'
                """).update() == 1;
    }
    // #endregion
    static long heavy() { long s = 0; for (int i = 0; i < 200_000_000; i++) s += i % 7; return s; }
    static void await(CountDownLatch l) { try { l.await(); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
    static int together(ExecutorService pool, java.util.function.IntPredicate work) throws Exception {
        var go = new CountDownLatch(1); var all = new ArrayList<Future<Boolean>>();
        for (int i = 0; i < REQUESTS; i++) { int n = i; all.add(pool.submit(() -> { go.await(); return work.test(n); })); }
        go.countDown(); int won = 0; for (var f : all) if (f.get()) won++; return won;
    }
}

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** DB를 50ms 기다리는 요청을 여러 방법으로 처리해요. DB는 동시에 20개만 받을 수 있다고 해요. */
public class Pools {
    static final int DB_LIMIT = 20;
    static final AtomicInteger inDb = new AtomicInteger(), peak = new AtomicInteger(), rejectedByDb = new AtomicInteger();

    static void db() {                                                 // 한도를 넘으면 DB가 거절해요
        int now = inDb.incrementAndGet();
        peak.accumulateAndGet(now, Math::max);
        try { if (now > DB_LIMIT) { rejectedByDb.incrementAndGet(); return; } Thread.sleep(50); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        finally { inDb.decrementAndGet(); }
    }

    static void run(String name, ExecutorService pool, int requests, Runnable job) throws Exception {
        peak.set(0); rejectedByDb.set(0);
        var full = new AtomicInteger(); long t = System.nanoTime();
        try (pool) { for (int i = 0; i < requests; i++) try { pool.submit(job); } catch (RejectedExecutionException e) { full.incrementAndGet(); } }
        System.out.printf("%-26s %5d ms   DB에 동시에 %4d개   DB가 거절 %4d   줄이 차서 거절 %4d%n", name, (System.nanoTime() - t) / 1_000_000, peak.get(), rejectedByDb.get(), full.get());
    }

    public static void main(String[] args) throws Exception {
        int n = 1_000;
        run("플랫폼 스레드 20개", Executors.newFixedThreadPool(20), n, Pools::db);
        run("플랫폼 스레드 200개", Executors.newFixedThreadPool(200), n, Pools::db);
        run("가상 스레드, 제한 없음", Executors.newVirtualThreadPerTaskExecutor(), n, Pools::db);
        var permits = new Semaphore(DB_LIMIT);
        run("가상 스레드 + 세마포어 20", Executors.newVirtualThreadPerTaskExecutor(), n, () -> {
            try { permits.acquire(); } catch (InterruptedException e) { return; }
            try { db(); } finally { permits.release(); }
        });
        run("스레드 20 + 줄 100 + 거절", new ThreadPoolExecutor(20, 20, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(100)), n, Pools::db);
    }
}

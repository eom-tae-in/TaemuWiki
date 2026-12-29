import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 14-16 가상 스레드 심화 — 왜 풀에 담지 않나, 제한은 어떻게 거나.
 * 요청 400개: 모두 외부 API를 50 ms 기다리고, 그중 40개만 DB를 20 ms 써요. DB는 동시에 20개까지만 받아요.
 */
public class PoolDemo {
    static final int REQUESTS = 400, DB_LIMIT = 20;
    static final ThreadLocal<String> USER = new ThreadLocal<>();

    static final AtomicInteger dbNow = new AtomicInteger(), dbMax = new AtomicInteger(), leaked = new AtomicInteger();

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    static void db() {
        dbMax.accumulateAndGet(dbNow.incrementAndGet(), Math::max);
        sleep(20);
        dbNow.decrementAndGet();
    }

    static void handle(int id, Semaphore gate) {
        if (USER.get() != null) leaked.incrementAndGet();     // 앞사람이 남긴 값이 보이나?
        USER.set("user-" + id);                               // 일부러 remove()를 빼먹은 코드
        sleep(50);                                            // 외부 API
        if (id % 10 != 0) return;                             // 열에 아홉은 DB가 필요 없음
        if (gate == null) { db(); return; }
        gate.acquireUninterruptibly();                        // DB를 쓰는 그 구간만 줄 세우기
        try { db(); } finally { gate.release(); }
    }

    static void run(String name, ExecutorService executor, Semaphore gate) {
        dbNow.set(0); dbMax.set(0); leaked.set(0);
        long t = System.nanoTime();
        try (executor) {
            for (int i = 0; i < REQUESTS; i++) { int id = i; executor.submit(() -> handle(id, gate)); }
        }
        System.out.printf("%s: %,5d ms · DB 동시 사용 최대 %2d · 앞사람 값이 보인 요청 %3d%n",
                name, (System.nanoTime() - t) / 1_000_000, dbMax.get(), leaked.get());
    }

    public static void main(String[] args) {
        run("준비 운동           ", Executors.newVirtualThreadPerTaskExecutor(), new Semaphore(DB_LIMIT));
        ThreadFactory virtual = Thread.ofVirtual().factory();
        run("(가) 가상 스레드 20개 풀", Executors.newFixedThreadPool(DB_LIMIT, virtual), null);
        run("(나) 작업마다 새로, 제한 없음", Executors.newVirtualThreadPerTaskExecutor(), null);
        run("(다) 작업마다 새로 + DB만 Semaphore(20)", Executors.newVirtualThreadPerTaskExecutor(), new Semaphore(DB_LIMIT));

        int n = 100_000;
        long t = System.nanoTime();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { for (int i = 0; i < n; i++) ex.submit(() -> { }); }
        System.out.printf("가상 스레드 %,d개를 만들고 끝내기: %,d ms (하나에 약 %.1f µs)%n", n, (System.nanoTime() - t) / 1_000_000, (System.nanoTime() - t) / 1000.0 / n);
    }
}

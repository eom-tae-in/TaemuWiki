import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/** 가상 스레드 1만 개로도 갱신은 똑같이 사라지고, DB 연결은 늘어나지 않아요. */
public class ManyVirtual {
    static int plain; static int locked;
    static final ReentrantLock LOCK = new ReentrantLock();

    static double seconds(ExecutorService pool, int tasks, Callable<?> work) throws Exception {
        long t = System.nanoTime();
        try (pool) { for (int i = 0; i < tasks; i++) pool.submit(work); }   // 닫을 때 모두 끝나기를 기다려요
        return (System.nanoTime() - t) / 1e9;
    }
    public static void main(String[] args) throws Exception {
        Callable<?> wait100 = () -> { Thread.sleep(100); return null; };
        System.out.printf("100ms 기다리는 일 1만 개: 스레드 200개 풀 %.1f초, 가상 스레드 %.1f초%n",
                seconds(Executors.newFixedThreadPool(200), 10_000, wait100), seconds(Executors.newVirtualThreadPerTaskExecutor(), 10_000, wait100));

        // #region race
        Callable<?> bad = () -> {
            int seen = plain; Thread.sleep(1);
            plain = seen + 1;
            return null;
        };
        Callable<?> good = () -> {
            LOCK.lock();
            try { int seen = locked; locked = seen + 1; } finally { LOCK.unlock(); }
            return null;
        };
        // #endregion
        seconds(Executors.newVirtualThreadPerTaskExecutor(), 10_000, bad);
        seconds(Executors.newVirtualThreadPerTaskExecutor(), 10_000, good);
        System.out.printf("가상 스레드 1만 개가 1씩 더함: 그냥 %,d, 락 %,d%n", plain, locked);

        // #region pool
        var connections = new Semaphore(10);             // DB 연결 10개
        Callable<String> query = () -> {
            if (!connections.tryAcquire(300, TimeUnit.MILLISECONDS))
                return "연결을 못 얻음";
            try { Thread.sleep(20); return "조회함"; } finally { connections.release(); }
        };
        // #endregion
        for (int users : new int[]{100, 1_000}) {
            var results = new ConcurrentHashMap<String, Integer>();
            try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < users; i++) pool.submit(() -> results.merge(query.call(), 1, Integer::sum));
            }
            System.out.printf("연결 10개, 300ms까지 대기, 가상 스레드 %,d개: %s%n", users, new TreeMap<>(results));
        }
        if (locked != 10_000 || plain == 10_000) throw new AssertionError();
    }
}

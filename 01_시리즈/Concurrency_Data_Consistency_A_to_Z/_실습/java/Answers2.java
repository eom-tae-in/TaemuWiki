import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 2부 연습문제의 답을 직접 확인하는 프로그램이에요. 문제를 먼저 풀고 보세요. */
public class Answers2 {
    static boolean stop;
    static void quiet() { long n = 0; while (!stop) n++; }
    static void printing() { long n = 0; while (!stop) { n++; System.out.print(""); } }

    // #region max
    static void wrongMax(AtomicInteger max, int value) {
        if (value > max.get()) max.set(value);          // 그 사이 더 큰 값이 들어올 수 있어요
    }
    static void rightMax(AtomicInteger max, int value) {
        int seen = max.get();
        while (value > seen) {
            int now = max.compareAndExchange(seen, value);
            if (now == seen) return;                    // 바꿨어요
            seen = now;                                 // 새 최댓값과 다시 비교해요
        }
    }
    // #endregion

    // #region keyed
    /** 번호마다 자물쇠 하나. 쓰는 사람이 없으면 지워서 메모리가 늘지 않아요. */
    static class KeyedLock {
        private static class Entry { int users; }
        private final ConcurrentHashMap<String, Entry> locks =
                new ConcurrentHashMap<>();
        void run(String key, Runnable work) {
            Entry e = locks.compute(key, (k, old) -> {
                Entry x = old == null ? new Entry() : old;
                x.users++;
                return x;
            });
            try { synchronized (e) { work.run(); } }
            finally { locks.compute(key, (k, x) -> --x.users == 0 ? null : x); }
        }
        int size() { return locks.size(); }
    }
    // #endregion

    static boolean stops(Runnable loop) throws Exception {
        stop = false;
        var t = new Thread(loop); t.setDaemon(true); t.start();
        Thread.sleep(500); stop = true; t.join(1500);
        return !t.isAlive();
    }

    public static void main(String[] args) throws Exception {
        System.out.println("04장. 반복문만: " + (stops(Answers2::quiet) ? "멈춤" : "안 멈춤") + ", 출력을 넣으면: " + (stops(Answers2::printing) ? "멈춤" : "안 멈춤"));

        int wrong = 0;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var gate = new CyclicBarrier(2);
            for (int i = 0; i < 20_000; i++) {
                var a = new AtomicInteger(); var b = new AtomicInteger();
                var fs = new ArrayList<Future<?>>();
                for (int v : new int[]{5, 9}) fs.add(pool.submit(() -> { gate.await(); wrongMax(a, v); rightMax(b, v); return null; }));
                for (var f : fs) f.get();
                if (a.get() != 9) wrong++;
                if (b.get() != 9) throw new AssertionError();
            }
        }
        System.out.println("05장. 5와 9를 동시에 기록, 20,000번 중 최댓값이 5로 남음: 확인 후 쓰기 " + (wrong > 0 ? wrong + "번" : "이번에는 0번") + ", CAS 0번");

        String x = new String("B17"), y = new String("B17");
        System.out.println("06장. 같은 번호의 문자열 두 개가 같은 객체인가: " + (x == y) + ", intern() 뒤에는: " + (x.intern() == y.intern()));
        var locks = new KeyedLock(); int[] count = {0};
        try (var pool = Executors.newFixedThreadPool(8)) {
            for (int t = 0; t < 8; t++) pool.submit(() -> { for (int i = 0; i < 20_000; i++) locks.run(new String("B17"), () -> count[0]++); });
        }
        System.out.printf("06장. 번호별 락으로 더하기: %,d (기대 160,000), 끝난 뒤 남은 락 %d개%n", count[0], locks.size());
        if (count[0] != 160_000 || locks.size() != 0) throw new AssertionError();
    }
}

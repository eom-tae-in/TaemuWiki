import java.util.*;
import java.util.concurrent.*;

/** 스레드를 늘리면 언제까지 빨라질까요? 계산만 하는 일, 기다리는 일, 뒤에 한도가 있는 일을 비교해요. */
public class PoolSize {
    static volatile double sink;
    static void compute() { double x = 1; for (int i = 0; i < 400_000; i++) x = Math.sqrt(x + i); sink = x; }
    static final Semaphore CONNECTIONS = new Semaphore(10);     // DB 연결은 10개뿐

    static double perSecond(int threads, int tasks, Callable<Void> work) throws Exception {
        try (var pool = Executors.newFixedThreadPool(threads)) {
            var all = new ArrayList<Callable<Void>>(Collections.nCopies(tasks, work));
            long t = System.nanoTime();
            for (var f : pool.invokeAll(all)) f.get();
            return tasks / ((System.nanoTime() - t) / 1e9);
        }
    }
    public static void main(String[] args) throws Exception {
        Callable<Void> cpu = () -> { compute(); return null; };
        Callable<Void> io = () -> { Thread.sleep(20); return null; };
        Callable<Void> db = () -> { CONNECTIONS.acquire(); try { Thread.sleep(20); } finally { CONNECTIONS.release(); } return null; };
        perSecond(4, 2_000, cpu);
        System.out.println("코어 " + Runtime.getRuntime().availableProcessors() + "개, 1초에 끝낸 작업 수");
        System.out.println("스레드   계산만    20ms 기다림   20ms 기다림(연결 10개)");
        for (int n : new int[]{1, 4, 10, 40, 160})
            System.out.printf("%4d   %6.0f   %8.0f   %8.0f%n", n, perSecond(n, 600, cpu), perSecond(n, Math.max(40, n * 8), io), perSecond(n, Math.max(40, n * 4), db));
    }
}

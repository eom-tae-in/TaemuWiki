import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.*;

/** synchronized 안에서 기다리는 가상 스레드가 운반 스레드를 붙잡는지 봐요. 서로 다른 락을 써서 경쟁은 없어요. */
public class Pinned {
    static double seconds(Callable<?> work) throws Exception {
        long t = System.nanoTime();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) { for (int i = 0; i < 40; i++) pool.submit(work); }
        return (System.nanoTime() - t) / 1e9;
    }
    public static void main(String[] args) throws Exception {
        // #region pinned
        Callable<?> insideSync = () -> {
            synchronized (new Object()) { Thread.sleep(100); }
            return null;
        };
        Callable<?> insideLock = () -> {
            var lock = new ReentrantLock();
            lock.lock();
            try { Thread.sleep(100); } finally { lock.unlock(); }
            return null;
        };
        // #endregion
        seconds(() -> null);
        System.out.printf("Java %s, 코어 %d개, 100ms씩 쉬는 가상 스레드 40개: synchronized 안 %.1f초, ReentrantLock 안 %.1f초%n",
                Runtime.version().feature(), Runtime.getRuntime().availableProcessors(), seconds(insideSync), seconds(insideLock));
    }
}

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** 퀴즈 2 확인: 글쓴이 { a = 1; ready = true; a = 2; }  읽는이 { if (ready) r = a; } 를 500만 번 */
public class Quiz {
    static final class S { int a; volatile boolean ready; }
    static final int BATCH = 50_000, BATCHES = 100;
    static volatile CountDownLatch latch;

    public static void main(String[] args) throws Exception {
        S[] st = new S[BATCH];
        int[] res = new int[BATCH];
        AtomicInteger epoch = new AtomicInteger();
        Thread w = new Thread(() -> {
            for (int b = 1; b <= BATCHES; b++) {
                while (epoch.get() < b) Thread.onSpinWait();
                for (int i = 0; i < BATCH; i++) { S s = st[i]; s.a = 1; s.ready = true; s.a = 2; }
                latch.countDown();
            }
        });
        Thread r = new Thread(() -> {
            for (int b = 1; b <= BATCHES; b++) {
                while (epoch.get() < b) Thread.onSpinWait();
                for (int i = 0; i < BATCH; i++) { S s = st[i]; res[i] = s.ready ? s.a : -1; }
                latch.countDown();
            }
        });
        w.setDaemon(true); r.setDaemon(true); w.start(); r.start();
        TreeMap<Integer, Long> seen = new TreeMap<>();
        for (int b = 1; b <= BATCHES; b++) {
            for (int i = 0; i < BATCH; i++) st[i] = new S();
            latch = new CountDownLatch(2);
            epoch.set(b);
            latch.await();
            for (int i = 0; i < BATCH; i++) seen.merge(res[i], 1L, Long::sum);
        }
        System.out.println("ready를 못 봄(-1)과 a의 값별 횟수: " + seen);
    }
}

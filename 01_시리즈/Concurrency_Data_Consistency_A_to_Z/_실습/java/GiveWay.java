import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.*;
import java.util.function.IntSupplier;

/** 양보만 하다가 끝나지 않는 상황(라이브락)과, 한쪽이 계속 밀리는 상황(기아)이에요. */
public class GiveWay {
    // #region model
    /** 박자마다 둘이 움직여요. 부딪히면 정해진 박자만큼 쉬어요. 끝난 박자를 돌려줘요. */
    static int ticks(IntSupplier waitA, IntSupplier waitB, int limit) {
        int restA = 0, restB = 0;
        for (int tick = 1; tick <= limit; tick++) {
            boolean a = restA == 0, b = restB == 0;       // 이번 박자에 시도하나
            if (a != b) return tick;                      // 혼자 시도하면 둘 다 잡고 끝나요
            if (a) {                                      // 부딪혀서 양보
                restA = waitA.getAsInt();
                restB = waitB.getAsInt();
            } else { restA--; restB--; }
        }
        return -1;
    }
    // #endregion

    static int[] share(boolean fair) throws Exception {
        var lock = new ReentrantLock(fair);
        int[] got = new int[4];
        long end = System.nanoTime() + 300_000_000L;
        var ts = new Thread[4];
        for (int i = 0; i < 4; i++) {
            int me = i;
            ts[i] = new Thread(() -> {
                while (System.nanoTime() < end) {
                    lock.lock();
                    try { got[me]++; } finally { lock.unlock(); }
                }
            });
        }
        for (var t : ts) t.start();
        for (var t : ts) t.join();
        return got;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("[양보] 둘 다 1박자씩 쉬면: " + result(ticks(() -> 1, () -> 1, 10_000)));
        var r = new Random(7);
        int worst = 0; double sum = 0;
        for (int i = 0; i < 1000; i++) {
            int t = ticks(() -> r.nextInt(4), () -> r.nextInt(4), 10_000);
            if (t < 0) throw new AssertionError();
            worst = Math.max(worst, t); sum += t;
        }
        System.out.printf("[양보] 0~3박자를 무작위로 쉬면: 1,000번 모두 끝남, 평균 %.1f박자, 가장 길 때 %d박자%n", sum / 1000, worst);
        for (boolean fair : new boolean[]{false, true}) {
            int[] g = share(fair); long all = Arrays.stream(g).asLongStream().sum();
            Arrays.sort(g);
            System.out.printf("[차례] %s 락, 0.3초: 모두 %,d번, 가장 적게 얻은 스레드 %.0f%%, 가장 많이 얻은 스레드 %.0f%%%n",
                    fair ? "공정한" : "보통", all, 100.0 * g[0] / all, 100.0 * g[3] / all);
        }
    }
    static String result(int t) { return t < 0 ? "10,000박자가 지나도 끝나지 않음" : t + "박자에 끝남"; }
}

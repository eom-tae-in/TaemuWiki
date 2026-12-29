import java.util.*;
import java.util.concurrent.*;

/** 서버가 2초 멈췄는데 부하 실험은 괜찮다고 해요. 손님이 기다렸다 보내느냐, 제시간에 보내느냐의 차이예요. */
public class Omission {
    static final long START = System.nanoTime(); static final Semaphore door = new Semaphore(8);
    static double ms() { return (System.nanoTime() - START) / 1e6; }
    static void serve(double from, double to) throws InterruptedException {                       // 5ms 걸리는 일. 정한 구간에는 멈춰 있어요
        door.acquire(); try { double now = ms(); if (now >= from && now < to) Thread.sleep((long) (to - now)); Thread.sleep(5); } finally { door.release(); }
    }
    static void show(String name, List<Double> t) { Collections.sort(t); System.out.printf("  %-28s 요청 %,5d건   p50 %4.0fms   p99 %5.0fms   최대 %5.0fms%n", name, t.size(), t.get(t.size() / 2), t.get((int) (t.size() * 0.99)), t.get(t.size() - 1)); }

    public static void main(String[] args) throws Exception {
        List<Double> closed = Collections.synchronizedList(new ArrayList<>()), open = Collections.synchronizedList(new ArrayList<>());
        double a = ms(), stall = a + 4_000;
        // region closed
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int u = 0; u < 4; u++) pool.submit(() -> {                                  // 네 명이 답을 받아야 다음 것을 보내요
                while (ms() < a + 10_000) { double t = ms(); serve(stall, stall + 2_000); closed.add(ms() - t); Thread.sleep(5); }
                return null; });
        }
        // endregion
        double b = ms(), stall2 = b + 4_000;
        // region open
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 3_800; i++) {                                                 // 답과 상관없이 초당 380건씩 제시간에 보내요
                double due = b + i / 380.0 * 1_000; while (ms() < due) Thread.sleep(0, 200_000);
                pool.submit(() -> { serve(stall2, stall2 + 2_000); open.add(ms() - due); return null; });
            }
        }
        // endregion
        System.out.println("10초 동안 돌리는데 중간에 서버가 2초 멈춰요"); show("답을 받아야 다음을 보냄", closed); show("정한 시각에 보냄", open);
    }
}

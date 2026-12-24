package moduta;

import java.util.concurrent.*;

/** 순서를 sleep으로 맞추면, 컴퓨터가 바쁠 때 시험이 헛돌아요. */
class SleepOrLatch {
    static final int ROUNDS = 300;
    public static void main(String[] args) throws Exception {
        int cores = Runtime.getRuntime().availableProcessors();
        for (boolean busy : new boolean[]{false, true}) {
            var burn = new java.util.ArrayList<Thread>(); if (busy) for (int i = 0; i < cores * 4; i++) { var t = new Thread(() -> { while (!Thread.currentThread().isInterrupted()) Math.sqrt(ThreadLocalRandom.current().nextDouble()); }); t.setDaemon(true); t.start(); burn.add(t); }
            int slept = 0, latched = 0; for (int i = 0; i < ROUNDS; i++) { if (sleeping() == 2) slept++; if (TenThousand.forced(false) == 2) latched++; }
            System.out.printf("%s: 틀린 코드를 잡아낸 비율. sleep으로 %d/%d, 신호로 %d/%d%n", busy ? "바쁜 컴퓨터" : "한가한 컴퓨터", slept, ROUNDS, latched, ROUNDS);
            burn.forEach(Thread::interrupt); for (var t : burn) t.join();
            if (latched != ROUNDS) throw new AssertionError("신호는 늘 잡아야 해요");
        }
    }
    // #region sleep
    /** A가 읽고 10ms 쉬는 동안 B도 읽었겠지, 하고 믿는 시험. */
    static int sleeping() throws Exception {
        var bike = new TenThousand.Bike(false);
        bike.afterRead = () -> sleep(10);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(bike::take);
            sleep(5);                                    // A가 읽었겠지
            var b = pool.submit(bike::take);
            return (a.get() ? 1 : 0) + (b.get() ? 1 : 0);
        }
    }
    // #endregion
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
}

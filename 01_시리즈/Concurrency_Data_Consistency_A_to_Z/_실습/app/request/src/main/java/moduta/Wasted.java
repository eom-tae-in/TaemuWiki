package moduta;

import static moduta.Each.*;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 손님은 1초만 기다려요. 서버는 하나에 0.3초씩 걸려요. 손님이 떠난 일까지 하면 어떻게 될까요? */
class Wasted {
    static final long PATIENCE = 1000, WORK = 300;
    static void run(String name, boolean checkDeadline) throws Exception {
        var useful = new AtomicInteger(); var wasted = new AtomicInteger(); var skipped = new AtomicInteger(); var worker = Executors.newSingleThreadExecutor();
        long start = System.nanoTime(); var last = new CompletableFuture<Long>();
        for (int i = 0; i < 10; i++) worker.submit(() -> {
            long deadline = start + PATIENCE * 1_000_000;                        // 손님이 함께 보낸 마감
            // #region check
            if (checkDeadline && System.nanoTime() > deadline) {
                skipped.incrementAndGet();
                return null;                          // 받을 사람이 없는 일은 버려요
            }
            // #endregion
            Thread.sleep(WORK); (System.nanoTime() <= deadline ? useful : wasted).incrementAndGet(); return null;
        });
        Thread.sleep(PATIENCE);                                                   // 이제 새 손님이 와요
        long came = System.nanoTime(); worker.submit(() -> { try { Thread.sleep(WORK); } finally { last.complete((System.nanoTime() - came) / 1_000_000); } return null; });
        long waited = last.get(10, TimeUnit.SECONDS); worker.shutdown();
        say("%s: 제때 끝난 일 %d, 떠난 뒤에 한 일 %d, 버린 일 %d, 새 손님이 기다린 시간 %.1f초", name, useful.get(), wasted.get(), skipped.get(), waited / 1000.0);
    }
    public static void main(String[] args) throws Exception {
        run("마감을 안 봄", false); run("마감을 봄", true); System.exit(0);
    }
}

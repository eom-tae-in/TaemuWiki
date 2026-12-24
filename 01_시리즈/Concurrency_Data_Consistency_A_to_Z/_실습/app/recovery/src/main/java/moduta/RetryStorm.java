package moduta;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 1초에 250건을 하는 서버에 200명씩 와요. 2초째에 1초만 멈췄을 뿐인데, 그 뒤로 나아질까요? */
class RetryStorm {
    static final int PER_SECOND = 200, SECONDS = 12; static final long PATIENCE = 300;     // 손님은 0.3초 기다려요
    record Task(CompletableFuture<Boolean> answer, long leaves) { }
    public static void main(String[] args) throws Exception {
        for (var c : new Object[][]{{"다시 안 보냄", 1, 0, 9.0}, {"세 번까지 바로 다시", 3, 0, 9.0}, {"세 번까지, 떠난 손님은 건너뜀", 3, 1, 9.0}, {"세 번까지, 제때 못 끝낼 일은 건너뜀", 3, 21, 9.0}, {"다시 보내기는 열에 하나까지", 3, 0, 0.1}}) run((String) c[0], (int) c[1], (int) c[2], (double) c[3]);
    }
    static void run(String name, int tries, int needMs, double budget) throws Exception {
        var line = new LinkedBlockingQueue<Task>(); long begin = System.nanoTime(); var workers = new java.util.ArrayList<Thread>(); var sent = new AtomicInteger(); var again = new AtomicInteger(); long need = needMs * 1_000_000L; var good = new AtomicIntegerArray(SECONDS);
        for (int i = 0; i < 5; i++) workers.add(Thread.startVirtualThread(() -> { try { while (true) {
            long at = (System.nanoTime() - begin) / 1_000_000; if (at >= 2000 && at < 3000) Thread.sleep(3000 - at);       // 1초 멈춤
            // #region work
            Task t = line.take();
            long left = t.leaves() - System.nanoTime();  // 손님이 기다려 줄 시간
            if (need > 0 && left < need) continue;       // 해도 못 받아요
            Thread.sleep(20);                            // 한 건에 20ms
            t.answer().complete(true);
            // #endregion
        } } catch (InterruptedException end) { } }));
        try (var guests = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < PER_SECOND * SECONDS; i++) {
                long due = begin + i * 1_000_000_000L / PER_SECOND; int second = i / PER_SECOND; TimeUnit.NANOSECONDS.sleep(due - System.nanoTime());
                guests.submit(() -> { for (int n = 0; n < tries; n++) { if (n > 0 && again.incrementAndGet() > (sent.get() - again.get()) * budget) { again.decrementAndGet(); return null; } var t = new Task(new CompletableFuture<>(), System.nanoTime() + PATIENCE * 1_000_000); sent.incrementAndGet(); line.add(t); try { t.answer().get(PATIENCE, TimeUnit.MILLISECONDS); good.incrementAndGet(second); return null; } catch (TimeoutException late) { } } return null; });
            }
        }
        workers.forEach(Thread::interrupt); int[] at = {1, 4, 11};
        System.out.printf("%s: 보낸 횟수 %,d(손님 %,d명). 제때 답을 받은 손님은 멈추기 전 %d%%, 다시 움직인 2초 뒤 %d%%, 9초 뒤 %d%%%n", name, sent.get(), PER_SECOND * SECONDS, good.get(at[0]) * 100 / PER_SECOND, good.get(at[1]) * 100 / PER_SECOND, good.get(at[2]) * 100 / PER_SECOND);
    }
}

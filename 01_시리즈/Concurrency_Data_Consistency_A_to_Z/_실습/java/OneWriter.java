import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 자료를 만지는 스레드를 하나로 정하고, 나머지는 부탁만 해요. 락이 하나도 없어요. */
public class OneWriter {
    record Ask(String bike, String user, CompletableFuture<Boolean> answer) {}

    static class Station implements AutoCloseable {
        // #region fields
        private final Map<String, String> holder = new HashMap<>();   // work()만 만져요
        private final BlockingQueue<Ask> asks = new ArrayBlockingQueue<>(100);
        private final Thread owner = new Thread(this::work, "대여소");
        // #endregion

        Station() { owner.start(); }

        // #region take
        CompletableFuture<Boolean> take(String bike, String user)
                throws InterruptedException {
            var answer = new CompletableFuture<Boolean>();
            if (!asks.offer(new Ask(bike, user, answer), 200, TimeUnit.MILLISECONDS))
                answer.completeExceptionally(new RejectedExecutionException("혼잡"));
            return answer;
        }
        // #endregion
        // #region work
        private void work() {
            try {
                while (true) {
                    var ask = asks.take();                 // 온 순서대로 하나씩
                    var before = holder.putIfAbsent(ask.bike(), ask.user());
                    ask.answer().complete(before == null);
                }
            } catch (InterruptedException stop) { /* 문을 닫아요 */ }
        }
        // #endregion
        public void close() throws InterruptedException {
            owner.interrupt(); owner.join();
            for (Ask left; (left = asks.poll()) != null; ) left.answer().completeExceptionally(new RejectedExecutionException("종료"));
        }
    }

    public static void main(String[] args) throws Exception {
        var won = new AtomicInteger(); var lost = new AtomicInteger(); var busy = new AtomicInteger();
        try (var station = new Station(); var pool = Executors.newFixedThreadPool(50)) {
            for (int i = 0; i < 5_000; i++) {
                String bike = "B" + i % 10, user = "U" + i;
                pool.submit(() -> {
                    try { (station.take(bike, user).get(5, TimeUnit.SECONDS) ? won : lost).incrementAndGet(); }
                    catch (ExecutionException e) { busy.incrementAndGet(); }
                    return null;
                });
            }
            pool.shutdown(); pool.awaitTermination(20, TimeUnit.SECONDS);
            System.out.printf("자전거 10대, 요청 5,000건: 성공 %d, 이미 나감 %,d, 혼잡 %d%n", won.get(), lost.get(), busy.get());
        }
        if (won.get() != 10) throw new AssertionError();
    }
}

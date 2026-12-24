import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 3부 연습문제의 답이 정말 맞는지 확인해요. */
public class Answers3 {
    // #region stock
    static boolean sell(ConcurrentHashMap<String, Integer> stock, String item) {
        boolean[] sold = {false};                      // compute 안에서 정한 결과를 밖으로 꺼내요
        stock.computeIfPresent(item, (k, left) -> {
            if (left <= 0) return left;
            sold[0] = true;
            return left - 1;
        });
        return sold[0];
    }
    // #endregion
    static boolean sellInThreeSteps(ConcurrentHashMap<String, Integer> stock, String item) {
        if (stock.get(item) <= 0) return false;
        stock.put(item, stock.get(item) - 1);
        return true;
    }
    interface Sell { boolean run(ConcurrentHashMap<String, Integer> s, String i); }
    static int mostSold(Sell sell) throws Exception {
        int most = 0;
        for (int r = 0; r < 200; r++) {
            var stock = new ConcurrentHashMap<>(Map.of("헬멧", 10));
            var sold = new AtomicInteger();
            var go = new CyclicBarrier(4);
            try (var pool = Executors.newFixedThreadPool(4)) {
                for (int t = 0; t < 4; t++) pool.submit(() -> { go.await(); for (int i = 0; i < 50; i++) if (sell.run(stock, "헬멧")) sold.incrementAndGet(); return null; });
            }
            most = Math.max(most, sold.get());
        }
        return most;
    }

    // #region pool
    static ThreadPoolExecutor forPartner() {
        int together = 20;                 // 상대가 허락한 동시 호출 수
        int perSecond = together * 5;      // 한 번에 200ms → 스레드 하나가 1초에 5건
        int waiting = perSecond * 8 / 10;  // 1초 약속에서 호출 200ms를 뺀 800ms 동안 처리할 수
        return new ThreadPoolExecutor(together, together, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(waiting),
                new ThreadPoolExecutor.AbortPolicy());
    }
    // #endregion
    static void burst(int requests) throws Exception {
        var pool = forPartner();
        var worst = new AtomicLong(); var rejected = 0;
        for (int i = 0; i < requests; i++) {
            long asked = System.nanoTime();
            try { pool.execute(() -> { sleep(200); worst.accumulateAndGet((System.nanoTime() - asked) / 1_000_000, Math::max); }); }
            catch (RejectedExecutionException e) { rejected++; }
        }
        pool.shutdown(); pool.awaitTermination(10, TimeUnit.SECONDS);
        System.out.printf("한꺼번에 %d건: 스레드 20개, 줄 80자리, 거절 %d건, 받은 요청이 끝나기까지 최대 약 %.1f초%n", requests, rejected, worst.get() / 1000.0);
    }

    // #region once
    static final ConcurrentHashMap<String, CompletableFuture<String>> payments =
            new ConcurrentHashMap<>();
    static CompletableFuture<String> payOnce(String requestId, ExecutorService pool) {
        return payments.computeIfAbsent(requestId, id ->           // 같은 번호면 앞의 일을 함께 기다려요
                CompletableFuture.supplyAsync(() -> charge(id), pool));
    }
    // #endregion
    static final AtomicInteger charged = new AtomicInteger();
    static String charge(String id) { sleep(300); return "결제 " + charged.incrementAndGet() + "번째"; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    public static void main(String[] args) throws Exception {
        System.out.printf("08 헬멧 10개, 200번 중 가장 많이 판 수: 세 걸음 %d개, computeIfPresent %d개%n", mostSold(Answers3::sellInThreeSteps), mostSold(Answers3::sell));
        System.out.print("09 "); burst(150);
        try (var pool = Executors.newFixedThreadPool(4)) {
            String first;
            try { first = payOnce("req-1", pool).get(100, TimeUnit.MILLISECONDS); } catch (TimeoutException e) { first = "시간 초과"; }
            System.out.printf("10 첫 시도 %s, 같은 번호로 다시 물음 %s, 모두 %d번 결제%n", first, payOnce("req-1", pool).get(2, TimeUnit.SECONDS), charged.get());
        }
    }
}

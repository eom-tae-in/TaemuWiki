import java.util.*;
import java.util.concurrent.*;

/** 이어 붙인 일은 누가 실행할까요? 이미 끝난 일에 붙이면 붙인 사람이 해요. */
public class WhoRuns {
    static String me() { return Thread.currentThread().getName(); }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    static ExecutorService named(String name) { return Executors.newFixedThreadPool(2, r -> new Thread(r, name)); }

    public static void main(String[] args) throws Exception {
        try (var orders = named("주문 풀"); var notices = named("알림 풀")) {
            // #region who
            var slow = CompletableFuture.supplyAsync(
                    () -> { sleep(200); return "주문"; }, orders);
            var late = slow.thenApply(x -> me());                 // 아직 안 끝난 일에 붙임
            var done = CompletableFuture.supplyAsync(() -> "주문", orders);
            done.join(); sleep(50);
            var now = done.thenApply(x -> me());                  // 이미 끝난 일에 붙임
            var common = done.thenApplyAsync(x -> me());          // 실행기를 안 적음
            var chosen = done.thenApplyAsync(x -> me(), notices); // 실행기를 적음
            // #endregion
            System.out.println("끝나기 전에 thenApply        : " + late.join());
            System.out.println("끝난 뒤에 thenApply          : " + now.join());
            System.out.println("thenApplyAsync, 실행기 없이  : " + common.join().replaceAll("-worker-\\d+", ""));
            System.out.println("thenApplyAsync, 알림 풀 지정 : " + chosen.join());
        }
    }
}

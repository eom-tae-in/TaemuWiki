import java.util.*;
import java.util.concurrent.*;

/** 손님은 1초를 기다려요. 안에서 세 번 부르는데 저마다 1초씩 기다리면 약속이 깨져요. */
public class TimeBudget {
    // #region budget
    record Budget(long endAt) {
        static Budget of(long ms) {
            return new Budget(System.nanoTime() + ms * 1_000_000);
        }
        long left() { return Math.max(0, (endAt - System.nanoTime()) / 1_000_000); }
    }
    static String withBudget(ExecutorService pool, List<Callable<String>> calls,
                             long total) throws Exception {
        var budget = Budget.of(total);
        for (int i = 0; i < calls.size(); i++) {
            if (budget.left() < 50) return (i + 1) + "번째는 부르지 않고 끝냄";
            var call = pool.submit(calls.get(i));
            try { call.get(budget.left(), TimeUnit.MILLISECONDS); }   // 남은 만큼만
            catch (TimeoutException e) {
                call.cancel(true);
                return (i + 1) + "번째에서 시간을 다 씀";
            }
        }
        return "모두 끝남";
    }
    // #endregion
    static String eachOneSecond(ExecutorService pool, List<Callable<String>> calls) throws Exception {
        for (int i = 0; i < calls.size(); i++) {
            var call = pool.submit(calls.get(i));
            try { call.get(1_000, TimeUnit.MILLISECONDS); }
            catch (TimeoutException e) { call.cancel(true); return (i + 1) + "번째에서 시간을 다 씀"; }
        }
        return "모두 끝남";
    }
    public static void main(String[] args) throws Exception {
        Callable<String> slow = () -> { Thread.sleep(700); return "ok"; };
        var calls = List.of(slow, slow, slow);
        try (var pool = Executors.newFixedThreadPool(2)) {
            long t = System.nanoTime();
            System.out.printf("부를 때마다 1초 한도: %s, 모두 %.1f초%n", eachOneSecond(pool, calls), (System.nanoTime() - t) / 1e9);
            t = System.nanoTime();
            System.out.printf("모두 합쳐 1초 예산  : %s, 모두 %.1f초%n", withBudget(pool, calls, 1_000), (System.nanoTime() - t) / 1e9);
        }
    }
}

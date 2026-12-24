import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 기다리던 사람이 포기해도 일은 계속돼요. 세 가지 방법으로 포기해 보고, 일이 어떻게 됐는지 봐요. */
public class StillRunning {
    static final List<String> paid = new CopyOnWriteArrayList<>();   // 결제 장부

    // #region pay
    static String pay(String who) {
        try { Thread.sleep(1_000); }                    // 결제사가 느려요
        catch (InterruptedException e) {                // 멈춰 달라는 신호를 받으면
            Thread.currentThread().interrupt();
            return "그만둠";
        }
        paid.add(who);                                  // 장부에 적어요
        return "결제됨";
    }
    static String payIgnoring(String who) {
        try { Thread.sleep(1_000); }
        catch (InterruptedException e) { /* 신호를 삼켜요 */ }
        paid.add(who);
        return "결제됨";
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        try (var pool = Executors.newFixedThreadPool(4)) {
            // #region giveup
            var a = pool.submit(() -> pay("A"));
            try { a.get(100, TimeUnit.MILLISECONDS); }
            catch (TimeoutException e) { }              // 기다리기만 그만둬요

            var b = pool.submit(() -> pay("B"));
            try { b.get(100, TimeUnit.MILLISECONDS); }
            catch (TimeoutException e) { b.cancel(true); }   // 멈춰 달라고 신호해요

            var c = CompletableFuture.supplyAsync(() -> pay("C"), pool);
            try { c.get(100, TimeUnit.MILLISECONDS); }
            catch (TimeoutException e) { c.cancel(true); }   // 같은 이름, 다른 뜻

            var d = CompletableFuture.supplyAsync(() -> pay("D"), pool)
                    .orTimeout(100, TimeUnit.MILLISECONDS);
            // #endregion
            Thread.sleep(150);
            String dSeen = d.isCompletedExceptionally() ? "시간 초과" : "?";
            var e2 = pool.submit(() -> payIgnoring("E"));
            Thread.sleep(50); e2.cancel(true);
            System.out.println("포기한 직후의 장부: " + paid);
            System.out.println("호출자가 본 것: A 시간 초과, B 취소=" + b.isCancelled() + ", C 취소=" + c.isCancelled() + ", D " + dSeen + ", E 취소=" + e2.isCancelled());
            Thread.sleep(1_500);
            System.out.println("1.5초 뒤의 장부: " + new TreeSet<>(paid));
            if (!new TreeSet<>(paid).equals(new TreeSet<>(Set.of("A", "C", "D", "E")))) throw new AssertionError();
        }
    }
}

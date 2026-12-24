package moduta;

import java.util.*;
import java.util.concurrent.Callable;

/** 시험을 시험해요: 고친 코드는 통과시키고, 틀린 코드는 떨어뜨려야 쓸모 있는 시험이에요. */
class WhichTestCatches {
    interface Check { boolean passes(boolean safe) throws Exception; }
    public static void main(String[] args) throws Exception {
        var checks = new LinkedHashMap<String, Check>();
        // #region checks
        checks.put("한 명씩 차례로", safe -> {
            var bike = new TenThousand.Bike(safe);
            return bike.take() && !bike.take();
        });
        checks.put("둘을 동시에 100번", safe -> TenThousand.luck(safe, 100) == 0);
        checks.put("순서를 정하고 마지막 상태만 봄", safe -> {
            var bike = race(safe).bike();
            return !bike.free.get();                     // 자전거가 나갔나?
        });
        checks.put("순서를 정하고 성공한 사람을 셈", safe -> race(safe).winners() == 1);
        // #endregion
        for (var c : checks.entrySet()) {
            boolean good = c.getValue().passes(true), bad = c.getValue().passes(false);
            System.out.printf("%s: 고친 코드 %s, 틀린 코드 %s%n", c.getKey(), good ? "통과" : "실패", bad ? "통과" : "실패");
            if (!good || (bad == c.getKey().endsWith("셈"))) throw new AssertionError(c.getKey());
        }
    }
    record Result(TenThousand.Bike bike, int winners) { }
    static Result race(boolean safe) throws Exception {
        var gate = new java.util.concurrent.CyclicBarrier(2); var bike = new TenThousand.Bike(safe); bike.afterRead = () -> TenThousand.meet(gate); int won = 0;
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) { Callable<Boolean> one = bike::take; for (var f : pool.invokeAll(List.of(one, one))) if (f.get()) won++; }
        return new Result(bike, won);
    }
}

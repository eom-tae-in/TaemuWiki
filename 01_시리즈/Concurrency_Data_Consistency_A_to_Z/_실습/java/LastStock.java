import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 재고 10개를 200명이 동시에 사요. 세는 도구와 지키는 도구는 달라요. */
public class LastStock {
    // #region adder
    static boolean buyWithAdder(LongAdder left) {
        if (left.sum() <= 0) return false;    // 보고
        left.decrement();                     // 그다음에 뺌
        return true;
    }
    // #endregion
    // #region atomic
    static boolean buyWithCas(AtomicInteger left) {
        int seen = left.get();
        while (seen > 0) {
            int now = left.compareAndExchange(seen, seen - 1);
            if (now == seen) return true;     // 내가 뺐어요
            seen = now;                       // 그새 바뀐 값으로 다시 판단
        }
        return false;
    }
    // #endregion

    static int sold(BooleanSupplierEx buy) throws Exception {
        try (var pool = Executors.newFixedThreadPool(50)) {
            var gate = new CyclicBarrier(50);
            var sold = new AtomicInteger();
            var all = new java.util.ArrayList<Future<?>>();
            for (int t = 0; t < 50; t++) all.add(pool.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                for (int i = 0; i < 4; i++) if (buy.run()) sold.incrementAndGet();
                return null;
            }));
            for (var f : all) f.get(10, TimeUnit.SECONDS);
            return sold.get();
        }
    }
    interface BooleanSupplierEx { boolean run(); }

    public static void main(String[] args) throws Exception {
        int over = 0, most = 0;
        for (int i = 0; i < 300; i++) {
            var adder = new LongAdder(); adder.add(10);
            int n = sold(() -> buyWithAdder(adder));
            if (n > 10) over++;
            most = Math.max(most, n);
            var atomic = new AtomicInteger(10);
            int m = sold(() -> buyWithCas(atomic));
            if (m != 10 || atomic.get() != 0) throw new AssertionError("CAS " + m);
        }
        System.out.println("300번 실행, 재고 10개, 요청 200건");
        System.out.println("LongAdder로 보고 빼기: 10개보다 많이 판 실행 " + over + "번, 가장 많이 판 수 " + most);
        System.out.println("AtomicInteger로 CAS:   300번 모두 정확히 10개");
    }
}

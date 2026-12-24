import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 마일리지 1,000점에 +200과 -50을 동시에 반영해요. 맞는 답은 순서와 상관없이 1,150점이에요. */
public class LostUpdate {
    static int points;

    // #region wrong
    static void addWrong(int delta, CyclicBarrier gate) throws Exception {
        int seen = points;                 // 읽고
        gate.await(5, TimeUnit.SECONDS);   // 둘 다 읽은 다음에
        points = seen + delta;             // 계산한 값을 통째로 써요
    }
    // #endregion

    // #region right
    static void addRight(int delta, AtomicInteger shared, CyclicBarrier gate)
            throws Exception {
        gate.await(5, TimeUnit.SECONDS);
        shared.addAndGet(delta);           // 읽기·더하기·쓰기를 한 동작으로
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        var wrong = new TreeMap<Integer, Integer>();
        var right = new TreeMap<Integer, Integer>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 1000; i++) {
                points = 1000;
                var gate = new CyclicBarrier(2);
                var a = pool.submit(() -> { addWrong(200, gate); return null; });
                var b = pool.submit(() -> { addWrong(-50, gate); return null; });
                a.get(8, TimeUnit.SECONDS); b.get(8, TimeUnit.SECONDS);
                wrong.merge(points, 1, Integer::sum);

                var shared = new AtomicInteger(1000);
                var gate2 = new CyclicBarrier(2);
                var c = pool.submit(() -> { addRight(200, shared, gate2); return null; });
                var d = pool.submit(() -> { addRight(-50, shared, gate2); return null; });
                c.get(8, TimeUnit.SECONDS); d.get(8, TimeUnit.SECONDS);
                right.merge(shared.get(), 1, Integer::sum);
            }
        }
        System.out.println("읽고 나서 통째로 쓰기: " + show(wrong));
        System.out.println("한 동작으로 더하기:   " + show(right));
        if (wrong.containsKey(1150) || right.size() != 1) throw new AssertionError();
    }
    static String show(Map<Integer, Integer> m) {
        var out = new StringJoiner(", ");
        m.forEach((k, v) -> out.add(String.format("%,d점이 %d번", k, v)));
        return out.toString();
    }
}

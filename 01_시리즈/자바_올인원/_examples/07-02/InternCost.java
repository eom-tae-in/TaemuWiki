import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** 중복 제거: intern() vs 직접 만든 맵 (대략적인 비교, JMH 아님) */
public class InternCost {
    static final Map<String, String> CANON = new ConcurrentHashMap<>();
    static String canon(String s) { String old = CANON.putIfAbsent(s, s); return old != null ? old : s; }

    public static void main(String[] args) {
        int n = 2_000_000, distinct = 1000;
        String[] input = new String[n];
        for (int i = 0; i < n; i++) input[i] = "status-" + (i % distinct);   // 중복이 많은 데이터

        for (int round = 1; round <= 3; round++) {
            long t0 = System.nanoTime();
            Set<String> ids1 = Collections.newSetFromMap(new IdentityHashMap<>());
            for (String s : input) ids1.add(s.intern());
            long t1 = System.nanoTime();
            Set<String> ids2 = Collections.newSetFromMap(new IdentityHashMap<>());
            for (String s : input) ids2.add(canon(s));
            long t2 = System.nanoTime();
            System.out.printf("%d회차  intern: %4d ms (객체 %d개)   맵: %4d ms (객체 %d개)%n",
                    round, (t1 - t0) / 1_000_000, ids1.size(), (t2 - t1) / 1_000_000, ids2.size());
        }
    }
}

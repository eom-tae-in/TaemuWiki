import java.util.*;
import java.util.function.Supplier;

/** 같은 정수 100만 개를 담을 때 구조마다 힙을 얼마나 쓰는지 재요. */
public class Footprint {
    static Object keep;                       // 재는 동안 사라지지 않게 붙잡아요

    static long used() throws InterruptedException {
        for (int i = 0; i < 4; i++) { System.gc(); Thread.sleep(40); }
        Runtime r = Runtime.getRuntime();
        return r.totalMemory() - r.freeMemory();
    }

    public static void main(String[] args) throws Exception {
        int n = 1_000_000;
        Map<String, Supplier<Object>> cases = new LinkedHashMap<>();
        cases.put("int[]", () -> { int[] a = new int[n]; Arrays.setAll(a, i -> i + 1000); return a; });
        cases.put("ArrayList<Integer>", () -> { var a = new ArrayList<Integer>(n); for (int i = 0; i < n; i++) a.add(i + 1000); return a; });
        cases.put("ArrayDeque<Integer>", () -> { var a = new ArrayDeque<Integer>(n); for (int i = 0; i < n; i++) a.add(i + 1000); return a; });
        cases.put("LinkedList<Integer>", () -> { var a = new LinkedList<Integer>(); for (int i = 0; i < n; i++) a.add(i + 1000); return a; });
        cases.put("HashMap<Integer,Integer>", () -> { var a = new HashMap<Integer, Integer>(); for (int i = 0; i < n; i++) { Integer v = i + 1000; a.put(v, v); } return a; });
        cases.put("TreeMap<Integer,Integer>", () -> { var a = new TreeMap<Integer, Integer>(); for (int i = 0; i < n; i++) { Integer v = i + 1000; a.put(v, v); } return a; });
        used();
        for (var e : cases.entrySet()) {
            keep = null;
            long before = used();
            keep = e.getValue().get();
            System.out.printf("%-26s 원소 하나에 %5.1f바이트%n", e.getKey(), (used() - before) / (double) n);
        }
    }
}

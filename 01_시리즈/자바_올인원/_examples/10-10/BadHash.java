import java.util.*;

/** 나쁜 hashCode의 비용: 모든 키가 같은 칸에 몰리면 — Comparable이면 트리화가 구해 주고, 아니면 못 구한다 */
public class BadHash {
    record Good(int id) {}                                                             // record: 필드로 해시
    static final class ConstCmp implements Comparable<ConstCmp> {                       // 해시는 상수, 비교는 가능
        final int id; ConstCmp(int id) { this.id = id; }
        @Override public boolean equals(Object o) { return o instanceof ConstCmp c && c.id == id; }
        @Override public int hashCode() { return 42; }
        @Override public int compareTo(ConstCmp o) { return Integer.compare(id, o.id); }
    }
    static final class Const {                                                          // 해시는 상수, 비교 불가
        final int id; Const(int id) { this.id = id; }
        @Override public boolean equals(Object o) { return o instanceof Const c && c.id == id; }
        @Override public int hashCode() { return 42; }
    }
    interface Maker { Object make(int i); }

    static double run(int n, Maker m) {
        Object[] keys = new Object[n]; for (int i = 0; i < n; i++) keys[i] = m.make(i);
        double best = Double.MAX_VALUE; long hits = 0;
        for (int r = 0; r < 3; r++) {
            long s = System.nanoTime();
            Map<Object, Integer> map = new HashMap<>();
            for (int i = 0; i < n; i++) map.put(keys[i], i);
            for (int i = 0; i < n; i++) if (map.get(keys[i]) != null) hits++;
            best = Math.min(best, (System.nanoTime() - s) / 1e6);
        }
        return best;
    }
    public static void main(String[] args) {
        for (int n : new int[]{2_000, 20_000}) {
            System.out.printf("n=%,6d  put+get 전체: 좋은 해시 %.1f ms · 상수 해시+Comparable %.1f ms · 상수 해시(비교 불가) %.1f ms%n",
                    n, run(n, Good::new), run(n, ConstCmp::new), run(n, Const::new));
        }
    }
}

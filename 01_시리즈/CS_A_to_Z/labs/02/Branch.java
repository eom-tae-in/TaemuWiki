import java.util.*;

/** 같은 값들을, 섞인 순서와 정렬된 순서로 놓고 조건문을 통과시킨다. */
public class Branch {
    // region work
    static long work(int[] x) {
        long s = 0;
        for (int v : x) if (v >= 128) s += expensive(v); else s ^= v;
        return s;
    }
    static long expensive(int v) { return v * 31L + 7; }
    // endregion
    public static void main(String[] args) {
        int[] mixed = new Random(1).ints(1 << 20, 0, 256).toArray(); int[] sorted = mixed.clone(); Arrays.sort(sorted);
        for (int i = 0; i < 30; i++) { work(mixed); work(sorted); }
        List<Double> a = new ArrayList<>(), b = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            long t0 = System.nanoTime(); long s1 = work(mixed); long t1 = System.nanoTime(); long s2 = work(sorted); long t2 = System.nanoTime();
            if (s1 == 42 && s2 == 42) System.out.println();
            a.add((t1 - t0) / (double) mixed.length); b.add((t2 - t1) / (double) sorted.length);
        }
        Collections.sort(a); Collections.sort(b);
        System.out.printf("원소 하나당  섞인 순서 %.2fns   정렬된 순서 %.2fns   (15번 중 가운데 값)%n", a.get(7), b.get(7));
    }
}

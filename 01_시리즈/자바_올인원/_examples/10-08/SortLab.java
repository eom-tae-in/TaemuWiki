import java.util.*;
import java.util.concurrent.atomic.LongAdder;

/** 객체 정렬(TimSort)과 기본형 정렬(Dual-Pivot Quicksort)을 재고 세어 보기 (시간은 실행마다 다름) */
public class SortLab {
    static long sink;
    static double ms(Runnable r, int reps) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < reps; i++) { long s = System.nanoTime(); r.run(); best = Math.min(best, (System.nanoTime() - s) / 1e6); }
        return best;
    }
    static Integer[] boxed(int[] a) { Integer[] b = new Integer[a.length]; for (int i = 0; i < a.length; i++) b[i] = a[i]; return b; }

    public static void main(String[] args) {
        int n = 1_000_000;
        int[] random = new int[n];
        long x = 88172645463325252L;                                  // xorshift — 재현 가능한 의사 난수
        for (int i = 0; i < n; i++) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; random[i] = (int) (x >>> 33); }
        int[] sorted = random.clone(); Arrays.sort(sorted);
        int[] reversed = new int[n]; for (int i = 0; i < n; i++) reversed[i] = sorted[n - 1 - i];
        int[] fourRuns = new int[n];                                  // 정렬된 덩어리 4개를 이어 붙인 것
        for (int k = 0; k < 4; k++) { int[] part = Arrays.copyOfRange(random, k * n / 4, (k + 1) * n / 4); Arrays.sort(part); System.arraycopy(part, 0, fourRuns, k * n / 4, part.length); }
        int[] allSame = new int[n];

        // ① TimSort가 비교를 몇 번 할까 (Integer[] + 비교 횟수 세는 Comparator)
        System.out.println("① TimSort 비교 횟수 (n = 100만, n·log2(n) ≈ 1,993만)");
        for (var e : new LinkedHashMap<>(Map.of()) {{ put("무작위", random); put("이미 정렬됨", sorted); put("역순", reversed); put("정렬된 덩어리 4개", fourRuns); put("전부 같은 값", allSame); }}.entrySet()) {
            Integer[] b = boxed((int[]) e.getValue());
            LongAdder cnt = new LongAdder();
            Arrays.sort(b, (p, q) -> { cnt.increment(); return Integer.compare(p, q); });
            System.out.printf("   %-14s 비교 %,12d번 (원소당 %.1f)%n", e.getKey(), cnt.sum(), cnt.sum() / (double) n);
        }

        // ② 시간: 기본형 vs 객체, 무작위 vs 정렬됨
        System.out.printf("② int[] 정렬(Dual-Pivot Quicksort): 무작위 %.1f ms · 이미 정렬됨 %.1f ms%n",
                ms(() -> { int[] c = random.clone(); Arrays.sort(c); sink += c[0]; }, 7),
                ms(() -> { int[] c = sorted.clone(); Arrays.sort(c); sink += c[0]; }, 7));
        Integer[] rb = boxed(random), sb = boxed(sorted);
        System.out.printf("   Integer[] 정렬(TimSort): 무작위 %.1f ms · 이미 정렬됨 %.1f ms%n",
                ms(() -> { Integer[] c = rb.clone(); Arrays.sort(c); sink += c[0]; }, 7),
                ms(() -> { Integer[] c = sb.clone(); Arrays.sort(c); sink += c[0]; }, 7));
        int[] big = new int[10 * n]; for (int i = 0; i < big.length; i++) big[i] = random[i % n] ^ i;
        System.out.printf("③ int 1천만 개: Arrays.sort %.1f ms · Arrays.parallelSort %.1f ms (코어 %d개)%n",
                ms(() -> { int[] c = big.clone(); Arrays.sort(c); sink += c[0]; }, 5),
                ms(() -> { int[] c = big.clone(); Arrays.parallelSort(c); sink += c[0]; }, 5),
                Runtime.getRuntime().availableProcessors());
        System.out.println("(sink=" + sink % 10 + ")");
    }
}

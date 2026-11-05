import java.util.*;

/** int[] 100만 개 무작위 정렬 시간 — JVM 옵션으로 SIMD 인트린식을 끄고 켜며 비교 */
public class IntSort {
    public static void main(String[] args) {
        int n = 1_000_000; int[] a = new int[n]; long x = 88172645463325252L;
        for (int i = 0; i < n; i++) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; a[i] = (int) (x >>> 33); }
        double best = Double.MAX_VALUE; long sink = 0;
        for (int r = 0; r < 15; r++) { int[] c = a.clone(); long s = System.nanoTime(); Arrays.sort(c); best = Math.min(best, (System.nanoTime() - s) / 1e6); sink += c[r]; }
        System.out.printf("int[] 100만 개 무작위 정렬 최솟값: %.1f ms (sink=%d)%n", best, sink % 10);
    }
}

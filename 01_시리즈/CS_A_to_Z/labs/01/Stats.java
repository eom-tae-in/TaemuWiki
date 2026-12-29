import java.util.Arrays;

/** 평균은 같은데 느낌이 다른 두 서버, 그리고 백분위를 평균 내면 안 되는 이유. */
public class Stats {
    static double mean(int[] x) { return Arrays.stream(x).average().orElseThrow(); }
    static double variance(int[] x) { double m = mean(x); return Arrays.stream(x).mapToDouble(v -> (v - m) * (v - m)).average().orElseThrow(); }
    // region percentile
    /** 최근접 순위 방식: 작은 것부터 세어 전체의 p%를 처음으로 채우는 값 */
    static int percentile(int[] x, double p) {
        int[] s = x.clone(); Arrays.sort(s);
        return s[(int) Math.ceil(p / 100 * s.length) - 1];
    }
    // endregion
    static void show(String name, int[] x) {
        System.out.printf("%s  평균 %.1fms  표준편차 %.1fms  p50 %dms  p95 %dms  p99 %dms%n", name, mean(x), Math.sqrt(variance(x)), percentile(x, 50), percentile(x, 95), percentile(x, 99));
    }
    static int[] fill(int n, int usual, int slowCount, int slow) {
        int[] x = new int[n]; Arrays.fill(x, usual); for (int i = 0; i < slowCount; i++) x[i] = slow; return x;
    }
    public static void main(String[] args) {
        int[] a = fill(100, 80, 0, 0), b = fill(100, 42, 4, 992);
        show("서버 가", a); show("서버 나", b);
        int[] busy = fill(900, 50, 0, 0), sick = fill(100, 500, 0, 0), all = new int[1000];
        System.arraycopy(busy, 0, all, 0, 900); System.arraycopy(sick, 0, all, 900, 100);
        System.out.println("바쁜 서버 900건 p95 " + percentile(busy, 95) + "ms, 아픈 서버 100건 p95 " + percentile(sick, 95) + "ms");
        System.out.println("p95 두 개의 평균 " + (percentile(busy, 95) + percentile(sick, 95)) / 2 + "ms, 전체 1000건의 실제 p95 " + percentile(all, 95) + "ms, 실제 p90 " + percentile(all, 90) + "ms");
    }
}

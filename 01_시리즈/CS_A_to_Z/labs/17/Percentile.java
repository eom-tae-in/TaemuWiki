import java.util.*;

/** 평균은 같고 꼬리가 다른 두 서비스. 그리고 백분위를 잘못 합치는 경우 */
public class Percentile {
    static double mean(double[] a) { return Arrays.stream(a).average().orElse(0); }
    // region pct
    /** 작은 것부터 늘어놓고 p% 자리에 있는 값 */
    static double pct(double[] sorted, double p) { return sorted[Math.max(0, (int) Math.ceil(sorted.length * p / 100) - 1)]; }
    // endregion
    static void show(String name, double[] a) {
        double[] s = a.clone(); Arrays.sort(s);
        System.out.printf("  %-10s 평균 %5.1fms   p50 %5.1f   p95 %5.1f   p99 %6.1f   최대 %6.1f%n", name, mean(a), pct(s, 50), pct(s, 95), pct(s, 99), s[s.length - 1]);
    }
    public static void main(String[] args) {
        Random r = new Random(7); int n = 10_000; double[] even = new double[n], tail = new double[n];
        for (int i = 0; i < n; i++) {
            even[i] = Math.max(5, 60 + r.nextGaussian() * 8);
            tail[i] = i % 50 == 0 ? 1_000 + r.nextDouble() * 1_000 : Math.max(5, 30 + r.nextGaussian() * 5);      // 50명 중 한 명은 1~2초
        }
        System.out.println("[요청 10,000건]"); show("고른 서비스", even); show("꼬리가 긴", tail);

        double[] a = new double[9_900], b = new double[100];                       // 서버 A는 빠르고 요청이 많고, B는 느리고 요청이 적어요
        for (int i = 0; i < a.length; i++) a[i] = 20 + r.nextDouble() * 10; for (int i = 0; i < b.length; i++) b[i] = 900 + r.nextDouble() * 100;
        double[] all = new double[n]; System.arraycopy(a, 0, all, 0, a.length); System.arraycopy(b, 0, all, a.length, b.length);
        for (double[] x : List.of(a, b, all)) Arrays.sort(x);
        System.out.printf("[서버 둘의 p99를 합치면]%n  A의 p99 %.0fms(9,900건), B의 p99 %.0fms(100건)%n  둘의 평균 %.0fms   ← 틀린 값%n  요청을 모두 모아 다시 구한 p99 %.0fms, p99.5 %.0fms%n",
            pct(a, 99), pct(b, 99), (pct(a, 99) + pct(b, 99)) / 2, pct(all, 99), pct(all, 99.5));
        System.out.println("[화면 하나가 요청 여러 개를 함께 부를 때, 하나라도 p99보다 느릴 확률]");
        for (int k : new int[] {1, 10, 50, 100}) System.out.printf("  %3d개: %4.1f%%%n", k, 100 * (1 - Math.pow(0.99, k)));
    }
}

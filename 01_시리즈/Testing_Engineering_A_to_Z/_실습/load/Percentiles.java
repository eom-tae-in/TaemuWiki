import java.util.*;
import java.util.stream.*;

/** 평균과 백분위가 숨기는 것을 숫자로 봐요. 진짜 서버를 잰 값이 아니라 만든 값이에요. */
public class Percentiles {
    // #region at
    /** 작은 것부터 세워 놓고 p만큼 간 자리의 값. 자리는 1부터 세요. */
    static double at(double p, double[] ms) {
        double[] sorted = ms.clone(); Arrays.sort(sorted);
        return sorted[(int) Math.ceil(p * sorted.length) - 1];
    }
    // #endregion
    static double mean(double[] ms) { return Arrays.stream(ms).average().orElseThrow(); }
    static double[] many(int n, double ms) { double[] a = new double[n]; Arrays.fill(a, ms); return a; }
    static double[] join(double[]... parts) { return Arrays.stream(parts).flatMapToDouble(Arrays::stream).toArray(); }

    public static void main(String[] args) {
        System.out.println("평균이 같은 두 서버");
        double[] calm = many(100, 100), rough = join(many(95, 50), many(5, 1_050));
        for (var e : List.of(Map.entry("고른 서버", calm), Map.entry("가끔 멈추는 서버", rough)))
            System.out.printf("  %s: 평균 %.0fms, p50 %.0fms, p95 %.0fms, p99 %.0fms%n", e.getKey(), mean(e.getValue()), at(.5, e.getValue()), at(.95, e.getValue()), at(.99, e.getValue()));

        System.out.println("서버마다 구한 p95를 평균 내면");
        double[] fast = join(many(860, 40), many(40, 100)), slow = join(many(80, 200), many(20, 900));
        System.out.printf("  빠른 서버 900개 p95 %.0fms, 느린 서버 100개 p95 %.0fms%n", at(.95, fast), at(.95, slow));
        System.out.printf("  두 값의 평균 %.0fms, 천 개를 모아 구한 p95 %.0fms%n", (at(.95, fast) + at(.95, slow)) / 2, at(.95, join(fast, slow)));

        System.out.println("같은 서버의 p99를 1,000번씩 다시 재면 (진짜 p99는 " + Math.round(Math.exp(4 + .8 * 2.3263)) + "ms)");
        var random = new Random(7);
        for (int n : new int[]{20, 100, 1_000, 10_000}) {
            double[] seen = IntStream.range(0, 1_000).mapToDouble(i -> at(.99, random.doubles(n, 0, 1).map(u -> Math.exp(4 + .8 * random.nextGaussian())).toArray())).sorted().toArray();
            System.out.printf("  요청 %,d개로 재면: 열에 아홉은 %.0fms에서 %.0fms 사이%n", n, seen[49], seen[949]);
        }
        System.out.println("화면 하나가 호출 여러 번으로 이루어지면, p99보다 느린 것을 하나라도 만날 확률");
        for (int n : new int[]{1, 10, 50}) System.out.printf("  호출 %d번: %.1f%%%n", n, 100 * (1 - Math.pow(.99, n)));
    }
}

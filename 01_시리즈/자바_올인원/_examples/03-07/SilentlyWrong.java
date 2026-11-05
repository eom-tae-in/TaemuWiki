/**
 * 03-07 실습 — 숫자가 "조용히 틀리는" 경우와 "시끄럽게 실패하는" 경우
 *   java SilentlyWrong.java
 */
import java.util.*;
import java.util.stream.DoubleStream;
import java.math.BigDecimal;

public class SilentlyWrong {
    static void row(String expr, Object result) { System.out.printf("%-34s → %s%n", expr, result); }
    static void row(String expr, Runnable r) {
        try { r.run(); } catch (ArithmeticException e) { row(expr, "💥 ArithmeticException: " + e.getMessage()); }
    }

    public static void main(String[] args) {
        System.out.println("── 정수 ──");
        row("Integer.MAX_VALUE + 1", Integer.MAX_VALUE + 1);
        row("Integer.MIN_VALUE / -1", Integer.MIN_VALUE / -1);
        row("-Integer.MIN_VALUE", -Integer.MIN_VALUE);
        row("Math.abs(Integer.MIN_VALUE)", Math.abs(Integer.MIN_VALUE));
        int zero = 0;
        row("10 / 0", () -> row("10 / 0", 10 / zero));
        row("10 % 0", () -> row("10 % 0", 10 % zero));

        System.out.println("── 실수 ──");
        double dz = 0.0;
        row("10.0 / 0", 10.0 / dz);
        row("-10.0 / 0", -10.0 / dz);
        row("0.0 / 0", 0.0 / dz);
        row("10 % 0.0", 10 % dz);
        row("Math.sqrt(-1)", Math.sqrt(-1));
        row("1e308 * 10", 1e308 * 10);
        row("1e-320 / 1e10", 1e-320 / 1e10);
        row("Double.MAX_VALUE + 1 == MAX", Double.MAX_VALUE + 1 == Double.MAX_VALUE);
        row("0.1f == 0.1", 0.1f == 0.1);
        row("(double) 0.1f", (double) 0.1f);

        System.out.println("── Exact: 시끄럽게 실패하기 ──");
        row("Math.addExact(MAX, 1)", () -> Math.addExact(Integer.MAX_VALUE, 1));
        row("Math.multiplyExact(50_000, 50_000)", () -> Math.multiplyExact(50_000, 50_000));
        row("Math.absExact(MIN_VALUE)  (15+)", () -> Math.absExact(Integer.MIN_VALUE));
        row("Math.divideExact(MIN, -1)  (18+)", () -> Math.divideExact(Integer.MIN_VALUE, -1));
        row("Math.powExact(10, 10)  (25+)", () -> Math.powExact(10, 10));
        row("Math.clamp(3_000_000_000L, 0, 100) (21+)", Math.clamp(3_000_000_000L, 0, 100));

        System.out.println("── NaN과 -0.0 ──");
        double nan = Double.NaN;
        row("NaN == NaN", nan == nan);
        row("NaN != NaN", nan != nan);
        row("NaN < 1, NaN > 1", (nan < 1) + ", " + (nan > 1));
        row("Double.isNaN(NaN)", Double.isNaN(nan));
        row("Double.valueOf(NaN).equals(NaN)", Double.valueOf(nan).equals(nan));
        row("0.0 == -0.0", 0.0 == -0.0);
        row("Double.valueOf(0.0).equals(-0.0)", Double.valueOf(0.0).equals(-0.0));
        row("Double.compare(0.0, -0.0)", Double.compare(0.0, -0.0));
        row("Math.min(0.0, -0.0)", Math.min(0.0, -0.0));
        row("Math.max(NaN, 1)", Math.max(nan, 1));
        Set<Double> set = new HashSet<>(List.of(0.0, -0.0, nan));
        set.add(Double.NaN);
        row("HashSet{0.0, -0.0, NaN, NaN}.size()", set.size());
        double[] arr = { 3, nan, -0.0, 1, 0.0, Double.NEGATIVE_INFINITY };
        Arrays.sort(arr);
        row("Arrays.sort 결과", Arrays.toString(arr));

        System.out.println("── 더하기 1000만 번 ──");
        double naive = 0;
        for (int i = 0; i < 10_000_000; i++) naive += 0.1;
        row("for로 0.1을 1000만 번", naive);
        row("DoubleStream.sum (보정 합산)", DoubleStream.generate(() -> 0.1).limit(10_000_000).sum());
        double sum = 0, c = 0;                       // 카한 합산
        for (int i = 0; i < 10_000_000; i++) {
            double y = 0.1 - c;
            double t = sum + y;
            c = (t - sum) - y;
            sum = t;
        }
        row("카한 합산", sum);
        row("BigDecimal(\"0.1\") × 1000만", new BigDecimal("0.1").multiply(BigDecimal.valueOf(10_000_000)));

        System.out.println("── 실수 비교 ──");
        double a = 0.1 + 0.2, b = 0.3;
        row("a == b", a == b);
        row("Math.abs(a - b) < 1e-9", Math.abs(a - b) < 1e-9);
        row("Math.ulp(0.3)", Math.ulp(0.3));
        row("Math.ulp(1e16)", Math.ulp(1e16));
        double big1 = 1e16, big2 = 1e16 + 2;
        row("1e16 vs 1e16+2: 차이 < 1e-9 ?", Math.abs(big1 - big2) < 1e-9);
        row("상대 오차로 비교", Math.abs(big1 - big2) <= 1e-12 * Math.max(Math.abs(big1), Math.abs(big2)));
    }
}

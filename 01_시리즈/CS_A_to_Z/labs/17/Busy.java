import java.util.*;

/** 창구 하나, 손님은 제멋대로 와요. 창구가 바쁜 비율에 따라 얼마나 기다릴까요? 시계는 계산으로만 흘러요. */
public class Busy {
    /** 돌려주는 값: 평균 머문 시간, p99 (둘 다 처리 시간 10ms 기준) */
    static double[] run(double busy, int servers, boolean regular, long seed) {
        Random r = new Random(seed); int n = 1_000_000; double mean = 10, gap = mean / busy / servers, now = 0; double[] free = new double[servers], stay = new double[n];
        for (int i = 0; i < n; i++) {
            now += regular ? gap : -Math.log(1 - r.nextDouble()) * gap;
            double work = regular ? mean : -Math.log(1 - r.nextDouble()) * mean;
            int s = 0; for (int k = 1; k < servers; k++) if (free[k] < free[s]) s = k;
            double start = Math.max(now, free[s]); free[s] = start + work; stay[i] = free[s] - now;
        }
        double avg = Arrays.stream(stay).average().orElse(0); Arrays.sort(stay); return new double[] {avg, stay[(int) (n * 0.99)]};
    }
    public static void main(String[] args) {
        System.out.println("처리는 평균 10ms. 표의 값은 기다림까지 합친 시간이에요");
        System.out.println("  바쁜 비율   창구 1개 평균 / p99      공식 10÷(1−비율)   창구 4개 평균 / p99     딱딱 맞춰 올 때");
        for (double b : new double[] {0.5, 0.7, 0.8, 0.9, 0.95}) {
            double[] one = run(b, 1, false, 1), four = run(b, 4, false, 2), reg = run(b, 1, true, 3);
            System.out.printf("  %4.0f%%      %5.0fms / %5.0fms         %5.0fms           %5.0fms / %5.0fms        %5.0fms%n", b * 100, one[0], one[1], 10 / (1 - b), four[0], four[1], reg[0]);
        }
    }
}

import java.util.*;

/** 연습문제 36. 창구 셋, 하나에 50ms. 정한 간격으로 온 손님이 기다린 시간을 계산해요. */
public class Queue {
    public static void main(String[] args) {
        for (int rate : new int[]{40, 60, 75}) {
            double[] free = new double[3]; var took = new ArrayList<Double>();
            for (int i = 0; i < rate * 10; i++) {
                double at = i * 1000.0 / rate; Arrays.sort(free);
                double start = Math.max(at, free[0]); free[0] = start + 50; took.add(free[0] - at);
            }
            Collections.sort(took); int n = took.size();
            System.out.printf("1초에 %d명씩 10초: 손님 %d명, p50 %.0fms, p95 %.0fms, 가장 오래 %.0fms%n", rate, n, took.get((int) Math.ceil(.5 * n) - 1), took.get((int) Math.ceil(.95 * n) - 1), took.getLast());
        }
        int[] ms = {90, 90, 90, 90, 90, 90, 90, 90, 90, 100, 100, 100, 100, 110, 110, 120, 130, 150, 400, 2000}; int n = ms.length;
        System.out.printf("스무 개: 평균 %.0fms, p50 %dms, p95 %dms, p99 %dms%n", Arrays.stream(ms).average().orElseThrow(), ms[(int) Math.ceil(.5 * n) - 1], ms[(int) Math.ceil(.95 * n) - 1], ms[(int) Math.ceil(.99 * n) - 1]);
    }
}

import java.util.Random;

/**
 * 기다렸다가 보내는 Wi-Fi의 경쟁 방식을 아주 단순하게 흉내 내요.
 * 모두가 늘 보낼 것이 있고, 서로의 신호를 모두 들을 수 있고, 충돌 말고는 손실이 없다고 가정해요.
 */
public class WifiContention {
    static final double SLOT_US = 9;           // 한 칸을 기다리는 시간
    static final double OVERHEAD_US = 100;     // 프레임마다 드는 준비, 확인 응답 등의 시간(어림값)
    static final int FRAME_BITS = 1500 * 8 * 8;   // 여덟 개를 묶어 보낸다고 가정

    public static void main(String[] args) {
        System.out.println("기기가 늘어날 때 (모두 300Mbit/s로 보냄)");
        System.out.println("  기기   충돌한 차례   합계 Mbit/s   한 대당 Mbit/s");
        for (int n : new int[]{1, 2, 5, 10, 20, 50}) {
            double[] rates = new double[n];
            java.util.Arrays.fill(rates, 300);
            Result r = run(rates);
            System.out.printf("  %3d   %9.1f%%   %11.1f   %14.1f%n", n, r.collision * 100, r.total, r.total / n);
        }
        System.out.println("\n느린 기기가 섞일 때 (다섯 대)");
        show("모두 300Mbit/s", 300, 300, 300, 300, 300);
        show("한 대만 6Mbit/s", 300, 300, 300, 300, 6);
    }

    static void show(String name, double... rates) {
        Result r = run(rates);
        System.out.printf("  %-14s 빠른 기기 한 대 %.1f Mbit/s, 합계 %.1f Mbit/s%n", name, r.perStation[0], r.total);
    }

    record Result(double total, double collision, double[] perStation) {}

    static Result run(double[] rates) {
        Random random = new Random(7);
        int n = rates.length;
        int[] window = new int[n], wait = new int[n];
        double[] bits = new double[n];
        for (int i = 0; i < n; i++) { window[i] = 16; wait[i] = random.nextInt(16); }
        double us = 0; long turns = 0, collisions = 0;
        while (turns < 200_000) {
            int min = Integer.MAX_VALUE;
            for (int w : wait) min = Math.min(min, w);
            us += min * SLOT_US;
            int senders = 0; double longest = 0;
            for (int i = 0; i < n; i++) {
                wait[i] -= min;
                if (wait[i] == 0) { senders++; longest = Math.max(longest, FRAME_BITS / rates[i]); }
            }
            us += longest + OVERHEAD_US;
            turns++;
            if (senders > 1) collisions++;
            for (int i = 0; i < n; i++) {
                if (wait[i] != 0) { continue; }
                if (senders == 1) { bits[i] += FRAME_BITS; window[i] = 16; }
                else window[i] = Math.min(1024, window[i] * 2);
                wait[i] = 1 + random.nextInt(window[i]);
            }
        }
        double sum = 0; double[] per = new double[n];
        for (int i = 0; i < n; i++) { per[i] = bits[i] / us; sum += per[i]; }
        return new Result(sum, (double) collisions / turns, per);
    }
}

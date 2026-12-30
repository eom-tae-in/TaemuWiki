/** CSMA/CD의 최소 프레임과 물러나기 시간을 계산해요. */
public class Backoff {
    public static void main(String[] args) {
        double[] mbps = {10, 100};
        System.out.println("슬롯 시간 = 512비트를 보내는 시간");
        for (double r : mbps) {
            double us = 512 / r;
            System.out.printf("  %4.0f Mbit/s: %6.2f us, 그동안 신호가 가는 거리 약 %,.0f m (왕복이면 절반)%n",
                    r, us, us * 200);                 // 구리선에서 1us에 약 200m로 어림해요
        }
        System.out.println("\n충돌 횟수에 따른 물러나기 (10 Mbit/s)");
        for (int n : new int[]{1, 2, 3, 5, 10, 16}) {
            int max = (1 << Math.min(n, 10)) - 1;
            if (n == 16) { System.out.println("  16번째: 포기하고 위층에 알려요"); continue; }
            System.out.printf("  %2d번째: 0~%4d칸 가운데 하나, 평균 %,9.1f us%n", n, max, max / 2.0 * 51.2);
        }
    }
}

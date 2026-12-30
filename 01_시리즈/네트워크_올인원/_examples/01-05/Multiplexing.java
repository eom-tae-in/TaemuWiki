import java.util.Random;

/** 회선 교환과 패킷 교환이 한 회선에 받을 수 있는 사용자 수를 비교해요. JDK 25에서 실행했어요. */
public class Multiplexing {
    static final int CAPACITY = 10;        // 10 Mbps 회선에서 동시에 1 Mbps를 쓸 수 있는 사람 수
    static final double ACTIVE = 0.1;      // 한 사람이 데이터를 보내는 시간의 비율

    /** 사용자 n명 중 동시에 보내는 사람이 CAPACITY를 넘을 확률 (이항분포) */
    static double overload(int n) {
        double within = 0, term = Math.pow(1 - ACTIVE, n);   // 0명이 보낼 확률
        for (int k = 0; k <= CAPACITY; k++) {
            within += term;
            term *= (double) (n - k) / (k + 1) * ACTIVE / (1 - ACTIVE);
        }
        return 1 - within;
    }

    static double simulate(int n, int rounds, Random random) {
        int over = 0;
        for (int r = 0; r < rounds; r++) {
            int active = 0;
            for (int u = 0; u < n; u++) if (random.nextDouble() < ACTIVE) active++;
            if (active > CAPACITY) over++;
        }
        return (double) over / rounds;
    }

    public static void main(String[] args) {
        Random random = new Random(42);
        System.out.println("회선 교환: 최대 " + CAPACITY + "명");
        for (int n : new int[] {10, 20, 35, 50, 70, 100}) {
            System.out.printf("패킷 교환 %3d명: 넘칠 확률 %.4f (모의실험 %.4f)%n",
                    n, overload(n), simulate(n, 200_000, random));
        }
    }
}

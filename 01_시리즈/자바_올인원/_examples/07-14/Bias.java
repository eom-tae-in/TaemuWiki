import java.util.Random;

/** 나머지(%)로 범위를 줄이면 생기는 치우침 */
public class Bias {
    public static void main(String[] args) {
        Random r = new Random(1);
        int n = 1_500_000_000, trials = 2_000_000, cut = 647_483_648;   // 2^31 - 1,500,000,000
        int lowMod = 0, lowBound = 0;
        for (int i = 0; i < trials; i++) {
            if ((r.nextInt() & Integer.MAX_VALUE) % n < cut) lowMod++;
            if (r.nextInt(n) < cut) lowBound++;
        }
        System.out.printf("[0, %,d)에 들어갈 기대 비율 %.3f%n", cut, (double) cut / n);
        System.out.printf("  나머지(%%) 방식      : %.3f  ← 낮은 값이 더 자주%n", (double) lowMod / trials);
        System.out.printf("  nextInt(bound) 방식 : %.3f%n", (double) lowBound / trials);
    }
}

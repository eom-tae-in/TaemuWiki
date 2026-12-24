package quality.ch35;

import java.util.Random;

/** 재시도가 무엇을 가리는지, 조금씩 흔들리는 테스트가 모이면 어떻게 되는지 계산하고 흉내 내요. */
public class RetryMath {
    public static void main(String[] args) {
        var random = new Random(7);
        int days = 100_000;
        System.out.println("진짜 결함이 있어 열 번에 세 번 실패하는 테스트");
        for (int tries = 1; tries <= 4; tries++) {
            int red = 0;
            for (int d = 0; d < days; d++) { boolean ok = false; for (int t = 0; t < tries && !ok; t++) ok = random.nextDouble() >= 0.3; if (!ok) red++; }
            System.out.printf("  %d번까지 다시 하면 빨간색이 되는 비율: 계산 %.1f%%, 흉내 %.1f%%%n", tries, 100 * Math.pow(0.3, tries), 100.0 * red / days);
        }
        System.out.println("백 번에 한 번 실패하는 테스트가 모이면");
        for (int n : new int[]{1, 10, 100, 500}) System.out.printf("  %d개: 전체가 빨간색일 확률 %.1f%%%n", n, 100 * (1 - Math.pow(0.99, n)));
        System.out.println("고친 뒤 열 번 통과했을 때, 아직 안 고쳐졌는데도 그럴 확률");
        for (double p : new double[]{0.5, 0.3, 0.1, 0.01}) System.out.printf("  원래 %.0f%% 실패하던 것: %.1f%%%n", 100 * p, 100 * Math.pow(1 - p, 10));
    }
}

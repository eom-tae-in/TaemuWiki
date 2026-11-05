/** 13-01 퀴즈 2 확인: 암달의 법칙 */
public class Quiz {
    static double speedup(double serial, int cores) { return 1 / (serial + (1 - serial) / cores); }

    public static void main(String[] args) {
        System.out.printf("코어 4개: %.2f배 · 코어 16개: %.2f배 · 코어 1,000개: %.2f배 · 한계: %.1f배%n",
                speedup(0.1, 4), speedup(0.1, 16), speedup(0.1, 1000), 1 / 0.1);
    }
}

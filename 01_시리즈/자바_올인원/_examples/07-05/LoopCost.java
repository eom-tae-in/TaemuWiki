/** 반복문 안의 += 는 여전히 느려요 — invokedynamic도 반복을 합쳐 주지는 못해요 */
public class LoopCost {
    static String plus(int n) {
        String s = "";
        for (int i = 0; i < n; i++) s += i % 10;
        return s;
    }
    static String builder(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(i % 10);
        return sb.toString();
    }

    public static void main(String[] args) {
        for (int warm = 0; warm < 3; warm++) { plus(5_000); builder(5_000); }
        for (int n : new int[]{10_000, 20_000, 40_000, 80_000}) {
            long t0 = System.nanoTime(); String a = plus(n);    long t1 = System.nanoTime();
            String b = builder(n);                               long t2 = System.nanoTime();
            System.out.printf("n=%,6d   += : %,8.1f ms   StringBuilder: %6.2f ms   같은 결과? %b%n",
                    n, (t1 - t0) / 1e6, (t2 - t1) / 1e6, a.equals(b));
        }
    }
}

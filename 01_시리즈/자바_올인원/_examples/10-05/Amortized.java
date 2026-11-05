import java.util.*;

/** 분할 상환 O(1): 1천만 번 add — 기본 용량 vs 미리 크기 지정, 그리고 LinkedList */
public class Amortized {
    static long sink;
    static double ms(Runnable r) {
        for (int i = 0; i < 3; i++) r.run();
        double[] t = new double[5];
        for (int i = 0; i < t.length; i++) { long s = System.nanoTime(); r.run(); t[i] = (System.nanoTime() - s) / 1e6; }
        Arrays.sort(t); return t[t.length / 2];
    }
    public static void main(String[] args) {
        int n = 10_000_000;
        Integer[] boxed = new Integer[n]; for (int i = 0; i < n; i++) boxed[i] = i;   // 박싱 비용을 측정에서 뺀다
        double a = ms(() -> { List<Integer> l = new ArrayList<>(); for (Integer x : boxed) l.add(x); sink += l.size(); });
        double b = ms(() -> { List<Integer> l = new ArrayList<>(n); for (Integer x : boxed) l.add(x); sink += l.size(); });
        double c = ms(() -> { List<Integer> l = new LinkedList<>(); for (Integer x : boxed) l.add(x); sink += l.size(); });
        System.out.printf("1천만 번 add (중앙값): 기본 ArrayList %.0f ms · new ArrayList<>(n) %.0f ms · LinkedList %.0f ms%n", a, b, c);
        System.out.printf("원소 하나당: %.1f ns · %.1f ns · %.1f ns  (sink=%d)%n", a * 1e6 / n, b * 1e6 / n, c * 1e6 / n, sink % 10);
    }
}

import java.util.*;
import java.util.function.*;

/** 같은 연산, 다른 자료구조: n을 10배씩 키우며 연산 1번당 시간이 어떻게 변하는지 본다(대략적인 측정) */
public class Complexity {
    static long sink;   // JIT가 결과를 버리지 못하게

    /** ops번 실행하는 작업을 여러 번 재고, 연산 1번당 ns의 중앙값을 돌려준다 */
    static double nsPerOp(int ops, Runnable work) {
        for (int i = 0; i < 5; i++) work.run();                 // 워밍업
        double[] t = new double[7];
        for (int r = 0; r < t.length; r++) {
            long s = System.nanoTime(); work.run(); t[r] = (System.nanoTime() - s) / (double) ops;
        }
        Arrays.sort(t);
        return t[t.length / 2];
    }

    public static void main(String[] args) {
        int[] sizes = {1_000, 10_000, 100_000};
        System.out.println("연산 1번당 ns (중앙값) — n이 10배 커질 때의 변화를 보세요");
        System.out.printf("%-34s %10s %10s %10s%n", "작업", "n=1천", "n=1만", "n=10만");

        row("contains: ArrayList (O(n))", sizes, n -> {
            List<Integer> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(i);
            int q = 2_000; return new double[]{q, nsPerOp(q, () -> { for (int i = 0; i < q; i++) if (l.contains((i * 7919) % n)) sink++; })};
        });
        row("contains: TreeSet (O(log n))", sizes, n -> {
            Set<Integer> s = new TreeSet<>(); for (int i = 0; i < n; i++) s.add(i);
            int q = 100_000; return new double[]{q, nsPerOp(q, () -> { for (int i = 0; i < q; i++) if (s.contains((i * 7919) % n)) sink++; })};
        });
        row("contains: HashSet (O(1))", sizes, n -> {
            Set<Integer> s = new HashSet<>(); for (int i = 0; i < n; i++) s.add(i);
            int q = 100_000; return new double[]{q, nsPerOp(q, () -> { for (int i = 0; i < q; i++) if (s.contains((i * 7919) % n)) sink++; })};
        });
        row("get(i): ArrayList (O(1))", sizes, n -> {
            List<Integer> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(i);
            int q = 100_000; return new double[]{q, nsPerOp(q, () -> { for (int i = 0; i < q; i++) sink += l.get((i * 7919) % n); })};
        });
        row("get(i): LinkedList (O(n))", sizes, n -> {
            List<Integer> l = new LinkedList<>(); for (int i = 0; i < n; i++) l.add(i);
            int q = 1_000; return new double[]{q, nsPerOp(q, () -> { for (int i = 0; i < q; i++) sink += l.get((i * 7919) % n); })};
        });
        row("앞에서 빼서 뒤에 넣기: ArrayList", sizes, n -> {        // remove(0)은 뒤 원소를 모두 한 칸씩 당긴다
            List<Integer> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(i);
            int q = 2_000; return new double[]{q, nsPerOp(q, () -> { for (int i = 0; i < q; i++) l.add(l.remove(0)); })};
        });
        row("앞에서 빼서 뒤에 넣기: ArrayDeque", sizes, n -> {        // 원형 버퍼라 머리 위치만 옮긴다
            ArrayDeque<Integer> d = new ArrayDeque<>(); for (int i = 0; i < n; i++) d.add(i);
            int q = 100_000; return new double[]{q, nsPerOp(q, () -> { for (int i = 0; i < q; i++) d.addLast(d.pollFirst()); })};
        });
        System.out.println("(sink=" + (sink % 10) + ")");
    }

    static void row(String name, int[] sizes, IntFunction<double[]> f) {
        StringBuilder sb = new StringBuilder(String.format("%-34s", name));
        for (int n : sizes) sb.append(String.format(" %10.1f", f.apply(n)[1]));
        System.out.println(sb);
    }
}

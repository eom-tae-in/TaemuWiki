import java.util.*;

/** 10-14 실측 ⑨ — 스택(push N번 → pop N번)과 큐(offer·poll 번갈아). 실행마다 숫자는 조금씩 달라요. */
public class Perf {
    static long sink;
    static final Integer X = 42;

    public static void main(String[] args) {
        int n = 5_000_000;
        for (int round = 0; round < 5; round++) {
            long a = stack(new ArrayDeque<>(), n), b = stackOld(new Stack<>(), n), c = stack(new LinkedList<>(), n);
            long qa = queue(new ArrayDeque<>(), n), qc = queue(new LinkedList<>(), n);
            if (round == 4) {
                System.out.printf("⑨ 스택 push·pop %,d번씩: ArrayDeque %d ms · Stack %d ms · LinkedList %d ms%n", n, a, b, c);
                System.out.printf("  큐 offer·poll %,d번씩(크기 1,000 유지): ArrayDeque %d ms · LinkedList %d ms%n", n, qa, qc);
            }
        }
    }

    static long stack(Deque<Integer> d, int n) {
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) d.push(X);
        while (!d.isEmpty()) sink += d.pop();
        return (System.nanoTime() - t) / 1_000_000;
    }

    static long stackOld(Stack<Integer> s, int n) {
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) s.push(X);
        while (!s.empty()) sink += s.pop();
        return (System.nanoTime() - t) / 1_000_000;
    }

    static long queue(Queue<Integer> q, int n) {
        for (int i = 0; i < 1_000; i++) q.offer(X);
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) { q.offer(X); sink += q.poll(); }
        return (System.nanoTime() - t) / 1_000_000;
    }
}

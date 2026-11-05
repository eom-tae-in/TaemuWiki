import java.util.*;

/** 10-15 ⑧ — 한꺼번에 만들기(heapify) vs 하나씩 offer: 비교 횟수와 시간. 실행마다 시간은 조금씩 달라요. */
public class Heapify {
    static long compares;

    record Key(int v) implements Comparable<Key> {
        public int compareTo(Key o) { compares++; return Integer.compare(v, o.v); }
    }

    public static void main(String[] args) {
        int n = 1_000_000;
        Key[] random = new Key[n], desc = new Key[n];
        int x = 2463534;
        for (int i = 0; i < n; i++) { x ^= x << 13; x ^= x >>> 17; x ^= x << 5; random[i] = new Key(x); desc[i] = new Key(n - i); }
        for (int round = 0; round < 3; round++) {
            for (var e : List.of(Map.entry("무작위", random), Map.entry("내림차순", desc))) {
                List<Key> list = Arrays.asList(e.getValue());
                compares = 0;
                long t = System.nanoTime();
                PriorityQueue<Key> a = new PriorityQueue<>(list);           // heapify
                long t1 = System.nanoTime() - t, c1 = compares;
                compares = 0;
                t = System.nanoTime();
                PriorityQueue<Key> b = new PriorityQueue<>();
                for (Key k : list) b.offer(k);                              // 하나씩
                long t2 = System.nanoTime() - t, c2 = compares;
                compares = 0;
                t = System.nanoTime();
                while (!b.isEmpty()) b.poll();                              // 모두 꺼내기
                long t3 = System.nanoTime() - t, c3 = compares;
                if (round == 2 && a.size() == n)
                    System.out.printf("⑧ %s 100만 개: 생성자(heapify) 비교 %,d번 %d ms · offer 100만 번 비교 %,d번 %d ms · poll 100만 번 비교 %,d번 %d ms%n",
                            e.getKey(), c1, t1 / 1_000_000, c2, t2 / 1_000_000, c3, t3 / 1_000_000);
            }
        }
    }
}

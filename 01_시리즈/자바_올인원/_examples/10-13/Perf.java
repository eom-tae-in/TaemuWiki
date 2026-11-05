import java.util.*;

/** 10-13 실측 — ⑩ removeAll 절벽, ⑪ 용량과 반복 비용, ⑫ 세 구현체 넣기·찾기·돌기. 실행마다 숫자는 조금씩 달라요. */
public class Perf {
    static long sink;

    public static void main(String[] args) {
        // ⑩ removeAll: 인자 리스트가 집합보다 "하나 작을 때"와 "같을 때"
        int n = 30_000;
        List<Integer> base = new ArrayList<>();
        for (int i = 0; i < n; i++) base.add(i);
        for (int round = 0; round < 3; round++) {
            for (int m : new int[]{n - 1, n}) {
                Set<Integer> set = new HashSet<>(base);
                List<Integer> arg = new ArrayList<>(base.subList(0, m));
                long t = System.nanoTime();
                set.removeAll(arg);
                long ms = (System.nanoTime() - t) / 1_000_000;
                if (round == 2) System.out.printf("⑩ 집합 %,d개.removeAll(리스트 %,d개) → %,d ms, 남은 %d개%n", n, m, ms, set.size());
            }
        }
        Set<Integer> set = new HashSet<>(base);
        long t0 = System.nanoTime();
        set.removeAll(new HashSet<>(base));
        System.out.printf("  인자를 HashSet으로 감싸면 → %,d ms%n", (System.nanoTime() - t0) / 1_000_000);

        // ⑪ 원소 10개, 용량만 다른 HashSet 두 개를 10만 번 돌기
        Set<Integer> small = new HashSet<>(), huge = new HashSet<>(1 << 20);
        for (int i = 0; i < 10; i++) { small.add(i); huge.add(i); }
        for (int round = 0; round < 3; round++) {
            long a = iterate(small, 100_000), b = iterate(huge, 1_000);
            if (round == 2) System.out.printf("⑪ 원소 10개 한 바퀴: 기본 용량 %,d ns · 용량 2^20 %,d ns%n", a, b);
        }

        // ⑫ 100만 개: 넣기 · 찾기(100만 번) · 한 바퀴
        int N = 1_000_000;
        int[] keys = new int[N];
        int x = 2463534;
        for (int i = 0; i < N; i++) { x ^= x << 13; x ^= x >>> 17; x ^= x << 5; keys[i] = x; }
        Integer[] boxed = new Integer[N];
        for (int i = 0; i < N; i++) boxed[i] = keys[i];
        for (int round = 0; round < 4; round++) {
            StringBuilder sb = new StringBuilder("⑫ ");
            for (String kind : List.of("HashSet", "LinkedHashSet", "TreeSet")) {
                Set<Integer> s = switch (kind) { case "HashSet" -> new HashSet<>(); case "LinkedHashSet" -> new LinkedHashSet<>(); default -> new TreeSet<>(); };
                long a = System.nanoTime();
                for (Integer k : boxed) s.add(k);
                long b = System.nanoTime();
                int hit = 0;
                for (Integer k : boxed) if (s.contains(k)) hit++;
                long c = System.nanoTime();
                long sum = 0;
                for (Integer k : s) sum += k;
                long d = System.nanoTime();
                sink += hit + sum;
                sb.append(String.format("%s 넣기 %d ms · 찾기 %d ms · 돌기 %.1f ms   ", kind, (b - a) / 1_000_000, (c - b) / 1_000_000, (d - c) / 1e6));
            }
            if (round == 3) System.out.println(sb.toString().trim().replace("   ", "\n   "));
        }
    }

    static long iterate(Set<Integer> s, int times) {
        long t = System.nanoTime();
        for (int i = 0; i < times; i++) for (Integer v : s) sink += v;
        return (System.nanoTime() - t) / times;
    }
}

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Function;
import java.util.stream.*;

/** 10-21 컬렉션 실무 패턴 — ①~⑦. 실행마다 시간은 조금씩 달라요. */
public class PatternDemo {
    record Order(long id, String customer, int amount) {}
    static long sink;

    public static void main(String[] args) {
        List<String> words = List.of("apple", "avocado", "banana", "blueberry", "cherry", "apple", "banana", "apple");

        // ① 그룹 만들기: computeIfAbsent 한 줄 / groupingBy
        Map<Character, List<String>> byFirst = new TreeMap<>();
        for (String w : words) byFirst.computeIfAbsent(w.charAt(0), k -> new ArrayList<>()).add(w);
        Map<Character, List<String>> byFirst2 = words.stream().collect(Collectors.groupingBy(w -> w.charAt(0), TreeMap::new, Collectors.toList()));
        System.out.println("① computeIfAbsent → " + byFirst + " / groupingBy 같음? " + byFirst.equals(byFirst2));

        // ② 세기: merge / groupingBy + counting
        Map<String, Integer> count = new TreeMap<>();
        for (String w : words) count.merge(w, 1, Integer::sum);
        Map<String, Long> count2 = words.stream().collect(Collectors.groupingBy(Function.identity(), TreeMap::new, Collectors.counting()));
        System.out.println("② merge → " + count + " / counting → " + count2);

        // ③ id로 찾는 맵 만들기: toMap은 중복 키에서 예외
        List<Order> orders = List.of(new Order(1, "kim", 100), new Order(2, "lee", 200), new Order(1, "kim", 150));
        String dup = attempt(() -> orders.stream().collect(Collectors.toMap(Order::id, Function.identity())));
        Map<Long, Order> latest = orders.stream().collect(Collectors.toMap(Order::id, Function.identity(), (a, b) -> b, LinkedHashMap::new));
        System.out.println("③ toMap(중복 id) → " + dup + " / 병합 함수 (a, b) -> b → " + latest.values());

        // ④ 맵 순회: keySet + get vs entrySet
        Map<Integer, Integer> big = new HashMap<>();
        for (int i = 0; i < 1_000_000; i++) big.put(i, i);
        for (int round = 0; round < 5; round++) {
            long t = System.nanoTime();
            for (Integer k : big.keySet()) sink += big.get(k);
            long a = System.nanoTime() - t;
            t = System.nanoTime();
            for (Map.Entry<Integer, Integer> e : big.entrySet()) sink += e.getValue();
            long b = System.nanoTime() - t;
            if (round == 4) System.out.printf("④ 100만 항목 순회: keySet+get %.1f ms · entrySet %.1f ms%n", a / 1e6, b / 1e6);
        }

        // ⑤ 순서를 지키며 중복 제거
        List<String> dedup1 = new ArrayList<>(new LinkedHashSet<>(words));
        List<String> dedup2 = words.stream().distinct().toList();
        System.out.println("⑤ LinkedHashSet → " + dedup1 + " / distinct() → " + dedup2);

        // ⑥ 박싱의 값: 100만 개 합계
        int n = 1_000_000;
        int[] prim = new int[n];
        List<Integer> boxed = new ArrayList<>(n);
        for (int i = 0; i < n; i++) { prim[i] = i; boxed.add(i); }
        for (int round = 0; round < 5; round++) {
            long t = System.nanoTime(); long s1 = 0; for (int v : prim) s1 += v; long a = System.nanoTime() - t;
            t = System.nanoTime(); long s2 = 0; for (Integer v : boxed) s2 += v; long b = System.nanoTime() - t;
            sink += s1 + s2;
            if (round == 4) System.out.printf("⑥ 100만 개 합계: int[] %.2f ms · List<Integer> %.2f ms%n", a / 1e6, b / 1e6);
        }

        // ⑦ size()가 O(n)인 컬렉션: ConcurrentLinkedQueue
        ConcurrentLinkedQueue<Integer> clq = new ConcurrentLinkedQueue<>();
        for (int i = 0; i < 1_000_000; i++) clq.offer(i);
        for (int round = 0; round < 5; round++) {
            long t = System.nanoTime(); for (int i = 0; i < 100; i++) sink += clq.size(); long a = (System.nanoTime() - t) / 100;
            t = System.nanoTime(); for (int i = 0; i < 100; i++) sink += clq.isEmpty() ? 0 : 1; long b = (System.nanoTime() - t) / 100;
            if (round == 4) System.out.printf("⑦ 원소 100만 개 ConcurrentLinkedQueue: size() %,d ns · isEmpty() %,d ns%n", a, b);
        }
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { String m = e.getMessage(); if (m != null && m.contains(" (")) m = m.substring(0, m.indexOf(" (")); return e.getClass().getSimpleName() + (m != null ? ": " + m : ""); }
    }
}

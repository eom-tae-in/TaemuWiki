import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.*;
import java.util.stream.*;

/** 11-11 최종 연산 총정리 — ①~⑫ */
public class FinalDemo {
    public static void main(String[] args) {
        // ① toList() vs collect(Collectors.toList()) vs toUnmodifiableList()
        List<String> a = Stream.of("x", "y").toList();
        List<String> b = Stream.of("x", "y").collect(Collectors.toList());
        System.out.println("① toList()에 add → " + attempt(() -> a.add("z"))
                + " · collect(toList())에 add → " + attempt(() -> b.add("z")) + " " + b
                + "\n   null 원소: toList() → " + attempt(() -> Stream.of("x", null).toList())
                + " · toUnmodifiableList() → " + attempt(() -> Stream.of("x", null).collect(Collectors.toUnmodifiableList()))
                + "\n   클래스: " + a.getClass().getSimpleName() + " / " + b.getClass().getSimpleName());

        // ② toArray
        Object[] objs = Stream.of("a", "b").toArray();
        String[] strs = Stream.of("a", "b").toArray(String[]::new);
        System.out.println("② toArray() → " + objs.getClass().getSimpleName() + " · toArray(String[]::new) → " + strs.getClass().getSimpleName());

        // ③ reduce 세 가지 모양
        List<String> words = List.of("stream", "reduce", "fold");
        int total = words.stream().map(String::length).reduce(0, Integer::sum);
        Optional<String> longest = words.stream().reduce((x, y) -> x.length() >= y.length() ? x : y);
        int total3 = words.stream().reduce(0, (acc, w) -> acc + w.length(), Integer::sum);
        System.out.println("③ reduce(0, sum) → " + total + " · reduce(긴 쪽) → " + longest + " · reduce(0, 누적, 합치기) → " + total3
                + " · 빈 스트림 reduce(op) → " + Stream.<Integer>empty().reduce(Integer::sum));

        // ④ 항등원이 아닌 시작값을 병렬에 쓰면
        List<Integer> one2eight = IntStream.rangeClosed(1, 8).boxed().toList();
        System.out.println("④ reduce(10, sum): 순차 " + one2eight.stream().reduce(10, Integer::sum)
                + " · 병렬 " + one2eight.parallelStream().reduce(10, Integer::sum)
                + " · reduce(0, sum)+10: 병렬 " + (one2eight.parallelStream().reduce(0, Integer::sum) + 10));

        // ⑤ 결합 법칙이 안 맞는 연산(뺄셈)
        System.out.println("⑤ reduce(0, a-b): 순차 " + one2eight.stream().reduce(0, (x, y) -> x - y)
                + " · 병렬 " + one2eight.parallelStream().reduce(0, (x, y) -> x - y));

        // ⑥ count·min·max·sum·average
        record P(String name, int age) {}
        List<P> ps = List.of(new P("민지", 31), new P("준호", 17), new P("서연", 24));
        System.out.println("⑥ count " + ps.stream().count()
                + " · 최연소 " + ps.stream().min(Comparator.comparingInt(P::age)).map(P::name).orElse("-")
                + " · 최연장 " + ps.stream().max(Comparator.comparingInt(P::age)).map(P::name).orElse("-")
                + " · 나이 합 " + ps.stream().mapToInt(P::age).sum()
                + " · 평균 " + ps.stream().mapToInt(P::age).average()
                + " · 빈 평균 " + IntStream.empty().average());

        // ⑦ anyMatch·allMatch·noneMatch — 단락 평가와 빈 스트림
        int[] looked = {0};
        boolean any = IntStream.range(0, 1_000_000).peek(x -> looked[0]++).anyMatch(x -> x > 3);
        System.out.println("⑦ anyMatch(>3) " + any + " — 본 원소 " + looked[0] + "개"
                + " · 빈 스트림: allMatch " + Stream.empty().allMatch(x -> false)
                + " · anyMatch " + Stream.empty().anyMatch(x -> true)
                + " · noneMatch " + Stream.empty().noneMatch(x -> true));

        // ⑧ findFirst vs findAny (병렬), 순서 없는 소스의 findFirst
        Set<Integer> anyResults = new TreeSet<>(), firstResults = new TreeSet<>();
        List<Integer> big = IntStream.range(0, 100_000).boxed().toList();
        for (int i = 0; i < 30; i++) {
            anyResults.add(big.parallelStream().filter(x -> x % 7 == 3).findAny().orElseThrow());
            firstResults.add(big.parallelStream().filter(x -> x % 7 == 3).findFirst().orElseThrow());
        }
        System.out.println("⑧ 병렬 30번: findFirst 결과 " + firstResults + " · findAny 결과 " + anyResults.size() + "가지 " + preview(anyResults)
                + "\n   new HashSet<>(List.of(\"banana\",\"apple\",\"cherry\")).stream().findFirst() → " + new HashSet<>(List.of("banana", "apple", "cherry")).stream().findFirst().orElseThrow());

        // ⑨ forEach vs forEachOrdered (병렬)
        Queue<Integer> q1 = new ConcurrentLinkedQueue<>(), q2 = new ConcurrentLinkedQueue<>();
        IntStream.range(0, 12).parallel().forEach(q1::add);
        IntStream.range(0, 12).parallel().forEachOrdered(q2::add);
        System.out.println("⑨ 병렬 forEach → " + q1 + "\n   병렬 forEachOrdered → " + q2);

        // ⑩ null 원소를 findFirst하면
        System.out.println("⑩ Stream.of(null, \"a\").findFirst() → " + attempt(() -> Stream.of(null, "a").findFirst())
                + " · min(null 포함) → " + attempt(() -> Stream.of("b", null).min(Comparator.nullsFirst(Comparator.naturalOrder()))));

        // ⑪ 문자열 이어 붙이기: reduce vs joining
        List<String> many = IntStream.range(0, 20_000).mapToObj(i -> "item" + i).toList();
        for (int round = 0; round < 2; round++) {
            long t0 = System.nanoTime();
            String r1 = many.stream().reduce("", String::concat);
            long t1 = System.nanoTime();
            String r2 = many.stream().collect(Collectors.joining());
            long t2 = System.nanoTime();
            if (round == 1) System.out.printf("⑪ 2만 개 이어 붙이기: reduce(\"\", concat) %.1f ms · joining() %.2f ms (길이 %d = %d)%n",
                    (t1 - t0) / 1e6, (t2 - t1) / 1e6, r1.length(), r2.length());
        }

        // ⑫ iterator(): 최종 연산이지만 게으르게 하나씩
        Iterator<Integer> it = Stream.iterate(1, x -> x * 10).iterator();
        System.out.println("⑫ iterator()로 세 개만 꺼내기 → " + it.next() + ", " + it.next() + ", " + it.next());
    }

    static String preview(Set<Integer> s) {
        return s.stream().limit(5).map(String::valueOf).collect(Collectors.joining(", ", "[", s.size() > 5 ? ", …]" : "]"));
    }

    static String attempt(Supplier<?> s) {
        try { return String.valueOf(s.get()); }
        catch (RuntimeException e) { return e.getClass().getSimpleName(); }
    }
}

import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-07 함수 합성과 고차 함수 — ①~⑧ */
public class ComposeDemo {
    // ⑤ 고차 함수: 함수를 받아 "꾸민" 함수를 돌려줘요
    static <T, R> Function<T, R> logged(String name, Function<T, R> f) {
        return t -> {
            R r = f.apply(t);
            System.out.println("   [" + name + "] " + t + " → " + r);
            return r;
        };
    }

    static <T, R> Function<T, R> memoize(Function<T, R> f) {
        Map<T, R> cache = new HashMap<>();
        return t -> {
            R hit = cache.get(t);
            if (hit != null || cache.containsKey(t)) return hit;
            R r = f.apply(t);
            cache.put(t, r);
            return r;
        };
    }

    // ④ 커링 변환기: 인자 두 개짜리 함수를 "하나 받고 함수를 돌려주는" 함수로
    static <A, B, R> Function<A, Function<B, R>> curry(BiFunction<A, B, R> f) {
        return a -> b -> f.apply(a, b);
    }

    public static void main(String[] args) {
        // ① andThen과 compose: 순서가 반대
        Function<Integer, Integer> plus1 = x -> x + 1;
        Function<Integer, Integer> times2 = x -> x * 2;
        System.out.println("① plus1.andThen(times2).apply(3) = " + plus1.andThen(times2).apply(3)
                + " · plus1.compose(times2).apply(3) = " + plus1.compose(times2).apply(3)
                + " · identity().apply(3) = " + Function.<Integer>identity().apply(3));

        // ② Predicate 조합: and·or는 단락 평가
        Predicate<String> notEmpty = s -> { System.out.print("[notEmpty " + s + "] "); return !s.isEmpty(); };
        Predicate<String> shortWord = s -> { System.out.print("[short " + s + "] "); return s.length() <= 3; };
        System.out.print("② and(\"\"): ");
        System.out.println(notEmpty.and(shortWord).test(""));
        System.out.print("   or(\"abc\"): ");
        System.out.println(notEmpty.or(shortWord).test("abc"));
        List<String> words = List.of("java", "", "go", " ", "kotlin");
        System.out.println("   not(String::isBlank) → " + words.stream().filter(Predicate.not(String::isBlank)).toList()
                + " · isEqual(\"go\") → " + words.stream().filter(Predicate.isEqual("go")).count() + "개");

        // ③ Consumer.andThen: 앞이 던지면 뒤는 실행 안 됨
        List<String> log = new ArrayList<>();
        Consumer<String> save = s -> { if (s.isBlank()) throw new IllegalArgumentException("빈 값"); log.add("저장:" + s); };
        Consumer<String> audit = s -> log.add("감사:" + s);
        Consumer<String> both = save.andThen(audit);
        both.accept("A");
        try { both.accept(" "); } catch (IllegalArgumentException e) { log.add("예외:" + e.getMessage()); }
        System.out.println("③ " + log);

        // ④ 커링과 부분 적용
        Function<Integer, Function<Integer, Integer>> add = a -> b -> a + b;
        Function<Integer, Integer> add10 = add.apply(10);
        Function<String, Function<Integer, String>> rep = curry(String::repeat);
        System.out.println("④ add.apply(2).apply(3) = " + add.apply(2).apply(3) + " · add10.apply(5) = " + add10.apply(5)
                + " · curry(String::repeat).apply(\"ab\").apply(3) = " + rep.apply("ab").apply(3));

        // ⑤ 함수를 꾸미는 고차 함수
        int[] calls = {0};
        Function<Integer, Long> slowSquare = n -> { calls[0]++; return (long) n * n; };
        Function<Integer, Long> fast = memoize(slowSquare);
        System.out.println("⑤ logged:");
        Function<String, Integer> lenLogged = logged("length", String::length);
        lenLogged.andThen(logged("double", x -> x * 2)).apply("lambda");
        for (int i = 0; i < 5; i++) fast.apply(12);
        System.out.println("   memoize: 5번 불러서 실제 계산 " + calls[0] + "번, 결과 " + fast.apply(12));

        // ⑥ 설정으로 고른 함수 목록을 하나로 접기
        Map<String, UnaryOperator<String>> steps = Map.of("trim", String::trim, "lower", s -> s.toLowerCase(Locale.ROOT),
                "dash", s -> s.replace(' ', '-'));
        List<String> config = List.of("trim", "lower", "dash");
        Function<String, String> slug = config.stream().map(steps::get)
                .map(op -> (Function<String, String>) op)
                .reduce(Function.identity(), Function::andThen);
        System.out.println("⑥ [trim, lower, dash] 접기 → \"" + slug.apply("  Hello Java World ") + "\"");

        // ⑦ 아주 길게 합성하면: 호출할 때 단계마다 스택 프레임이 쌓여요
        for (int n : new int[]{1_000, 10_000, 100_000}) {
            Predicate<Integer> all = IntStream.range(0, n).mapToObj(i -> (Predicate<Integer>) x -> x >= 0)
                    .reduce(x -> true, Predicate::and);
            String result;
            try { result = String.valueOf(all.test(5)); } catch (StackOverflowError e) { result = "StackOverflowError"; }
            List<Predicate<Integer>> list = IntStream.range(0, n).mapToObj(i -> (Predicate<Integer>) x -> x >= 0).toList();
            System.out.println("⑦ 규칙 " + String.format("%,d", n) + "개: and로 합성 → " + result
                    + " · 목록에서 allMatch → " + list.stream().allMatch(p -> p.test(5)));
        }

        // ⑧ 합성한 함수 vs 한 번에 쓴 람다 (같은 계산, 1천만 번)
        Function<Integer, Integer> f1 = x -> x + 1, f2 = x -> x * 3, f3 = x -> x - 2, f4 = x -> x ^ 5;
        Function<Integer, Integer> composed = f1.andThen(f2).andThen(f3).andThen(f4);
        Function<Integer, Integer> direct = x -> (((x + 1) * 3) - 2) ^ 5;
        // 다른 합성도 섞어 andThen 안쪽 호출 지점을 여러 모양으로
        Function<Integer, Integer> other = f4.andThen(f3).andThen(f1).andThen(f2);
        long sink = 0;
        for (int round = 0; round < 3; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < 10_000_000; i++) sink += composed.apply(i & 1023) + other.apply(i & 511);
            long t1 = System.nanoTime();
            for (int i = 0; i < 10_000_000; i++) sink += direct.apply(i & 1023) + other.apply(i & 511);
            long t2 = System.nanoTime();
            if (round == 2) System.out.printf("⑧ 합성 4단계 %.1f ms · 한 번에 쓴 람다 %.1f ms (둘 다 같은 other 합성을 함께 호출, sink %d)%n",
                    (t1 - t0) / 1e6, (t2 - t1) / 1e6, sink % 10);
        }
    }
}

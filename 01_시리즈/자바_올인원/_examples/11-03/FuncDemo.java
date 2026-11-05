import java.io.IOException;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-03 함수형 인터페이스 — ①~⑦ (⑧은 errors/의 컴파일 오류) */
public class FuncDemo {
    @FunctionalInterface
    interface IOFunction<T, R> { R apply(T t) throws IOException; }   // ⑦ 검사 예외를 허락하는 나만의 인터페이스

    @FunctionalInterface
    interface TriFunction<A, B, C, R> { R apply(A a, B b, C c); }

    static long sink;

    public static void main(String[] args) throws Exception {
        // ① 기본 넷
        Function<String, Integer> len = String::length;
        Consumer<String> print = s -> System.out.print("[" + s + "]");
        Supplier<List<String>> fresh = ArrayList::new;
        Predicate<String> empty = String::isEmpty;
        System.out.print("① apply=" + len.apply("자바") + " test=" + empty.test("") + " get=" + fresh.get() + " accept→");
        print.accept("가");
        System.out.println();

        // ② java.util.function 지도: 몇 개이고 어떻게 나뉘나
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        List<String> names;
        try (Stream<Path> files = Files.list(jrt.getPath("/modules/java.base/java/util/function"))) {
            names = files.map(p -> p.getFileName().toString().replace(".class", "")).filter(n -> !n.contains("$") && !n.equals("package-info")).sorted().toList();
        }
        Map<String, Long> byPrefix = names.stream().collect(Collectors.groupingBy(
                n -> n.startsWith("Int") || n.startsWith("ToInt") || n.startsWith("ObjInt") ? "int"
                   : n.startsWith("Long") || n.startsWith("ToLong") || n.startsWith("ObjLong") ? "long"
                   : n.startsWith("Double") || n.startsWith("ToDouble") || n.startsWith("ObjDouble") ? "double"
                   : n.startsWith("Boolean") ? "boolean" : "객체", TreeMap::new, Collectors.counting()));
        System.out.println("② java.util.function 인터페이스 " + names.size() + "개 → " + byPrefix);

        // ③ 함수형 인터페이스인가? — 추상 메서드 수 세기(Object의 public 메서드는 빼요)
        for (Class<?> c : List.of(Runnable.class, Comparator.class, Function.class, Iterable.class, Iterator.class)) {
            long n = Arrays.stream(c.getMethods())
                    .filter(m -> java.lang.reflect.Modifier.isAbstract(m.getModifiers()))
                    .filter(m -> { try { Object.class.getMethod(m.getName(), m.getParameterTypes()); return false; } catch (NoSuchMethodException e) { return true; } })
                    .count();
            System.out.print((c == Runnable.class ? "③ " : " · ") + c.getSimpleName() + " 추상 " + n + "개" + (c.isAnnotationPresent(FunctionalInterface.class) ? "(@FI)" : ""));
        }
        System.out.println();

        // ④ 디폴트 메서드로 조립
        Function<Integer, Integer> plus1 = x -> x + 1, times2 = x -> x * 2;
        Predicate<String> blank = String::isBlank;
        List<String> words = List.of("a", " ", "", "bb");
        System.out.println("④ andThen(+1 후 ×2)=" + plus1.andThen(times2).apply(3) + " compose(×2 후 +1)=" + plus1.compose(times2).apply(3)
                + " / not(isBlank) → " + words.stream().filter(Predicate.not(blank)).toList()
                + " / minBy=" + BinaryOperator.minBy(Comparator.<Integer>naturalOrder()).apply(4, 9));

        // ⑤ 박싱 비용: 호출 지점에 람다가 여러 종류 섞이면(인라인이 어려우면) 박싱이 남아요
        List<Function<Integer, Integer>> boxed = List.of(x -> x * 31 + 7, x -> x * 17 + 3, x -> x ^ 0x5bd1e995);
        List<IntUnaryOperator> prim = List.of(x -> x * 31 + 7, x -> x * 17 + 3, x -> x ^ 0x5bd1e995);
        int[] data = new int[1_000_000];
        for (int i = 0; i < data.length; i++) data[i] = i * 7919;     // 캐시(-128~127) 밖의 값이 대부분
        for (int round = 0; round < 6; round++) {
            long t = System.nanoTime();
            for (int r = 0; r < 10; r++) for (int i = 0; i < data.length; i++) sink += boxed.get(i % 3).apply(data[i]);
            long a = System.nanoTime() - t;
            t = System.nanoTime();
            for (int r = 0; r < 10; r++) for (int i = 0; i < data.length; i++) sink += prim.get(i % 3).applyAsInt(data[i]);
            long b = System.nanoTime() - t;
            if (round == 5) System.out.printf("⑤ 람다 3종을 번갈아 1천만 번: Function<Integer,Integer> %.1f ms · IntUnaryOperator %.1f ms%n", a / 1e6, b / 1e6);
        }

        // ⑥ 이름이 뜻을 말해요: 같은 모양, 다른 인터페이스
        BiFunction<Integer, Integer, Integer> add1 = Integer::sum;
        BinaryOperator<Integer> add2 = Integer::sum;
        IntBinaryOperator add3 = Integer::sum;
        TriFunction<Integer, Integer, Integer, Integer> add4 = (a, b, c) -> a + b + c;
        System.out.println("⑥ " + add1.apply(1, 2) + " " + add2.apply(1, 2) + " " + add3.applyAsInt(1, 2) + " " + add4.apply(1, 2, 3)
                + " / BinaryOperator는 BiFunction? " + (add2 instanceof BiFunction));

        // ⑦ 검사 예외를 던지는 함수
        IOFunction<Path, Long> size = Files::size;
        Path tmp = Files.createTempFile("fi", ".txt");
        Files.writeString(tmp, "hello");
        System.out.println("⑦ IOFunction<Path, Long> → " + size.apply(tmp) + "바이트 / 없는 파일 → " + attempt(() -> size.apply(Path.of("no-such-file.txt"))));
        Files.delete(tmp);
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}

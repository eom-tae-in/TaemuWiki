import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/** 11-09 스트림 만들기 — ①~⑫ */
public class SourceDemo {
    public static void main(String[] args) throws Exception {
        // ① 배열에서: Arrays.stream vs Stream.of
        int[] prim = {1, 2, 3};
        Integer[] boxed = {1, 2, 3};
        System.out.println("① Arrays.stream(int[]).count()=" + Arrays.stream(prim).count()
                + " · Stream.of(int[]).count()=" + Stream.of(prim).count()
                + " · Stream.of(Integer[]).count()=" + Stream.of(boxed).count()
                + " · Arrays.stream(arr, 1, 3)=" + Arrays.stream(prim, 1, 3).boxed().toList());

        // ② 값 몇 개에서, 비어 있거나 null일 수 있는 값에서
        String maybe = System.getenv("NO_SUCH_VAR_11_09");       // 대개 null
        System.out.println("② Stream.of(\"a\",\"b\")=" + Stream.of("a", "b").toList()
                + " · Stream.empty().count()=" + Stream.empty().count()
                + " · Stream.ofNullable(null 값).count()=" + Stream.ofNullable(maybe).count()
                + " · Stream.of((String) null).count()=" + Stream.of((String) null).count());

        // ③ 무한 스트림: iterate(2인자), iterate(3인자), generate
        int[] counter = {0};
        System.out.println("③ iterate(1, x*2).limit(6)=" + Stream.iterate(1, x -> x * 2).limit(6).toList()
                + " · iterate(1, x<=100, x*3)=" + Stream.iterate(1, x -> x <= 100, x -> x * 3).toList()
                + " · generate(카운터).limit(4)=" + Stream.generate(() -> ++counter[0]).limit(4).toList());

        // ④ 3인자 iterate로 연결 구조 따라가기: 예외의 원인 사슬
        Exception chain = new IllegalStateException("주문 실패", new UncheckedIOException(new IOException("디스크 가득")));
        System.out.println("④ 원인 사슬: " + Stream.iterate((Throwable) chain, Objects::nonNull, Throwable::getCause)
                .map(t -> t.getClass().getSimpleName()).collect(Collectors.joining(" → ")));

        // ⑤ 숫자 범위
        System.out.println("⑤ IntStream.range(0,5)=" + IntStream.range(0, 5).boxed().toList()
                + " · rangeClosed(1,5) 합=" + IntStream.rangeClosed(1, 5).sum());

        // ⑥ 문자열에서: chars vs codePoints, lines, splitAsStream, results
        String s = "가😀";
        System.out.println("⑥ \"가😀\".chars().count()=" + s.chars().count() + " · codePoints().count()=" + s.codePoints().count()
                + " · chars() 첫 값=" + s.chars().findFirst().getAsInt() + "(int) → " + (char) s.chars().findFirst().getAsInt());
        String text = "첫 줄\n둘째 줄\r\n셋째 줄";
        System.out.println("   lines()=" + text.lines().toList()
                + " · splitAsStream=" + Pattern.compile("\\s*,\\s*").splitAsStream("a , b,c").toList()
                + " · matcher.results()=" + Pattern.compile("\\d+").matcher("주문 12개, 반품 3개").results().map(MatchResult::group).toList());

        // ⑦ 파일에서 (try로 닫기)
        Path dir = Files.createTempDirectory("src11-09");
        Files.writeString(dir.resolve("a.txt"), "ERROR 1\nINFO 2\nERROR 3\n");
        Files.createDirectories(dir.resolve("sub"));
        Files.writeString(dir.resolve("sub/b.log"), "x\n");
        try (Stream<String> lines = Files.lines(dir.resolve("a.txt"));
             Stream<Path> walk = Files.walk(dir)) {
            System.out.println("⑦ ERROR 줄 수=" + lines.filter(l -> l.startsWith("ERROR")).count()
                    + " · walk로 찾은 일반 파일=" + walk.filter(Files::isRegularFile).map(p -> dir.relativize(p).toString()).sorted().toList());
        }
        try (BufferedReader br = new BufferedReader(new StringReader("p\nq\nr"))) {
            System.out.println("   BufferedReader.lines()=" + br.lines().toList());
        }

        // ⑧ Map에서: entrySet을 스트림으로
        Map<String, Integer> stock = new HashMap<>(Map.of("사과", 5, "배", 12, "귤", 8));
        System.out.println("⑧ 재고 많은 순=" + stock.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(e -> e.getKey() + ":" + e.getValue()).toList());

        // ⑨ Iterator·Iterable밖에 없을 때
        Iterator<String> it = List.of("i1", "i2", "i3").iterator();
        Stream<String> fromIt = StreamSupport.stream(Spliterators.spliteratorUnknownSize(it, Spliterator.ORDERED), false);
        Iterable<Integer> iterable = () -> IntStream.range(0, 3).iterator();
        System.out.println("⑨ Iterator→" + fromIt.toList() + " · Iterable→" + StreamSupport.stream(iterable.spliterator(), false).toList());

        // ⑩ Optional과 builder
        List<Optional<String>> opts = List.of(Optional.of("x"), Optional.empty(), Optional.of("y"));
        Stream.Builder<String> b = Stream.builder();
        b.add("b1").add("b2");
        System.out.println("⑩ Optional::stream으로 빈 것 빼기=" + opts.stream().flatMap(Optional::stream).toList()
                + " · builder=" + b.build().toList());

        // ⑪ concat을 반복하면
        for (int n : new int[]{1_000, 10_000, 100_000}) {
            String r;
            try {
                Stream<Integer> deep = IntStream.range(0, n).mapToObj(Stream::of).reduce(Stream.empty(), Stream::concat);
                r = "원소 " + deep.toList().size() + "개";
            } catch (StackOverflowError e) { r = "StackOverflowError(" + e.getStackTrace()[0].getMethodName() + ")"; }
            String flat = "원소 " + IntStream.range(0, n).mapToObj(Stream::of).flatMap(x -> x).toList().size() + "개";
            System.out.println("⑪ concat " + String.format("%,d", n) + "번 → " + r + " · flatMap으로 → " + flat);
        }

        // ⑫ 소스마다 다른 성질(Spliterator 특성)
        Map<String, Spliterator<?>> sp = new LinkedHashMap<>();
        sp.put("ArrayList", new ArrayList<>(List.of(1, 2)).spliterator());
        sp.put("LinkedList", new LinkedList<>(List.of(1, 2)).spliterator());
        sp.put("HashSet", new HashSet<>(List.of(1, 2)).spliterator());
        sp.put("TreeSet", new TreeSet<>(List.of(1, 2)).spliterator());
        sp.put("List.of", List.of(1, 2).spliterator());
        sp.put("int[]", Arrays.stream(prim).spliterator());
        sp.put("Stream.of", Stream.of(1, 2).spliterator());
        sp.put("iterate", Stream.iterate(1, x -> x + 1).spliterator());
        sp.put("generate", Stream.generate(() -> 1).spliterator());
        try (Stream<String> fl = Files.lines(dir.resolve("a.txt"))) {
            sp.put("Files.lines", fl.spliterator());
            sp.forEach((k, v) -> System.out.println("⑫ " + String.format("%-12s", k) + flags(v.characteristics())
                    + (v.hasCharacteristics(Spliterator.SIZED) ? " 크기=" + v.estimateSize() : "")));
        }
    }

    static String flags(int c) {
        String[] names = {"ORDERED", "DISTINCT", "SORTED", "SIZED", "NONNULL", "IMMUTABLE", "CONCURRENT", "SUBSIZED"};
        int[] bits = {Spliterator.ORDERED, Spliterator.DISTINCT, Spliterator.SORTED, Spliterator.SIZED, Spliterator.NONNULL,
                Spliterator.IMMUTABLE, Spliterator.CONCURRENT, Spliterator.SUBSIZED};
        StringJoiner j = new StringJoiner(" ", "[", "]");
        for (int i = 0; i < names.length; i++) if ((c & bits[i]) != 0) j.add(names[i]);
        return j.toString();
    }
}

import java.lang.reflect.Field;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/**
 * 11-12 지연 평가와 파이프라인 내부 — ①~⑧
 * ①은 내부 필드를 읽어요: java --add-opens java.base/java.util.stream=ALL-UNNAMED -cp out PipeDemo
 */
public class PipeDemo {
    /** 원소를 어떤 방식으로 꺼내 갔는지 세는 소스 */
    static final class CountingSpliterator<T> implements Spliterator<T> {
        final List<T> data; int index; int tryAdvanceCalls, forEachRemainingCalls, handedOut;
        CountingSpliterator(List<T> data) { this.data = data; }
        public boolean tryAdvance(Consumer<? super T> action) {
            tryAdvanceCalls++;
            if (index >= data.size()) return false;
            handedOut++; action.accept(data.get(index++)); return true;
        }
        public void forEachRemaining(Consumer<? super T> action) {
            forEachRemainingCalls++;
            while (index < data.size()) { handedOut++; action.accept(data.get(index++)); }
        }
        public Spliterator<T> trySplit() { return null; }
        public long estimateSize() { return data.size() - index; }
        public int characteristics() { return ORDERED | SIZED | SUBSIZED; }
        String report() { return "tryAdvance " + tryAdvanceCalls + "번 · forEachRemaining " + forEachRemainingCalls + "번 · 꺼내 간 원소 " + handedOut + "개"; }
    }

    static final List<String> WORDS = List.of("apple", "fig", "kiwi", "banana", "plum", "cherry", "date", "melon");

    public static void main(String[] args) throws Exception {
        // ① 중간 연산은 단계 객체를 이어 붙일 뿐
        Stream<String> s = WORDS.stream().filter(w -> w.length() >= 4).map(String::toUpperCase).limit(2);
        System.out.println("① 조립만 한 스트림의 단계 사슬(뒤에서 앞으로):");
        printChain(s);

        // ② 원소를 꺼내 가는 방식: 단락 연산이 없으면 forEachRemaining 한 번, 있으면 tryAdvance로 하나씩
        CountingSpliterator<String> c1 = new CountingSpliterator<>(WORDS);
        List<String> r1 = StreamSupport.stream(c1, false).filter(w -> w.length() >= 4).map(String::toUpperCase).toList();
        CountingSpliterator<String> c2 = new CountingSpliterator<>(WORDS);
        List<String> r2 = StreamSupport.stream(c2, false).filter(w -> w.length() >= 4).map(String::toUpperCase).limit(2).toList();
        System.out.println("② filter→map→toList " + r1 + "\n   소스: " + c1.report()
                + "\n   filter→map→limit(2)→toList " + r2 + "\n   소스: " + c2.report());

        // ③ 이벤트 기록: 원소 하나가 끝까지, 그리고 limit이 차면 취소
        List<String> ev = new ArrayList<>();
        StreamSupport.stream(new CountingSpliterator<>(WORDS), false)
                .peek(w -> ev.add("src:" + w))
                .filter(w -> { boolean ok = w.length() >= 4; if (!ok) ev.add("✗" + w); return ok; })
                .map(w -> { ev.add("map:" + w); return w.toUpperCase(); })
                .limit(2)
                .forEach(w -> ev.add("out:" + w));
        System.out.println("③ " + String.join(" ", ev));

        // ④ sorted가 끼면: 앞에서는 전부 모이고(accept), end()에서 정렬해 쏟아냄 — 뒤의 limit이 차면 쏟기를 멈춤
        List<String> ev2 = new ArrayList<>();
        CountingSpliterator<String> c4 = new CountingSpliterator<>(WORDS);
        List<String> r4 = StreamSupport.stream(c4, false)
                .peek(w -> ev2.add("앞:" + w))
                .sorted()
                .peek(w -> ev2.add("뒤:" + w))
                .limit(2)
                .toList();
        System.out.println("④ sorted→limit(2) " + r4 + "\n   " + String.join(" ", ev2) + "\n   소스: " + c4.report());

        // ⑤ 단계마다 바뀌는 성질(스트림 플래그 → Spliterator 특성으로 확인)
        Map<String, Supplier<Stream<String>>> prefix = new LinkedHashMap<>();
        prefix.put("list.stream()", () -> new ArrayList<>(WORDS).stream());
        prefix.put("+ map", () -> new ArrayList<>(WORDS).stream().map(String::toUpperCase));
        prefix.put("+ map + filter", () -> new ArrayList<>(WORDS).stream().map(String::toUpperCase).filter(w -> w.length() > 4));
        prefix.put("+ map + filter + sorted", () -> new ArrayList<>(WORDS).stream().map(String::toUpperCase).filter(w -> w.length() > 4).sorted());
        prefix.put("+ … + sorted + distinct", () -> new ArrayList<>(WORDS).stream().map(String::toUpperCase).filter(w -> w.length() > 4).sorted().distinct());
        prefix.put("treeSet.stream()", () -> new TreeSet<>(WORDS).stream());
        prefix.put("treeSet + unordered()", () -> new TreeSet<>(WORDS).stream().unordered());
        prefix.forEach((k, sup) -> System.out.println("⑤ " + String.format("%-26s", k) + flags(sup.get().spliterator().characteristics())));

        // ⑥ 게으름의 이득: 비싼 map을 몇 번이나 부르나
        int[] calls = {0};
        Function<Integer, Integer> slow = x -> { calls[0]++; return x * x; };
        List<Integer> million = IntStream.range(0, 1_000_000).boxed().toList();
        List<Integer> eager = new ArrayList<>();
        for (int x : million) eager.add(slow.apply(x));            // 먼저 전부 변환(즉시)
        Integer firstBigEager = null;
        for (int y : eager) if (y > 10_000) { firstBigEager = y; break; }
        int eagerCalls = calls[0];
        calls[0] = 0;
        Integer firstBigLazy = million.stream().map(slow).filter(y -> y > 10_000).findFirst().orElseThrow();
        System.out.println("⑥ 100만 개 중 제곱이 10,000을 넘는 첫 값: 즉시 변환 " + firstBigEager + "(map " + String.format("%,d", eagerCalls)
                + "번) · 스트림 " + firstBigLazy + "(map " + calls[0] + "번)");

        // ⑦ 단계가 여러 개여도 소스는 한 번만 훑어요(루프 융합)
        CountingSpliterator<String> c7 = new CountingSpliterator<>(WORDS);
        long n7 = StreamSupport.stream(c7, false).map(String::trim).filter(w -> !w.isEmpty()).map(String::length).filter(n -> n > 3).count();
        System.out.println("⑦ map→filter→map→filter→count = " + n7 + " · 소스: " + c7.report());

        // ⑧ 조립 비용: 최종 연산 없이 100만 개 파이프라인을 만들면
        long t0 = System.nanoTime();
        int built = 0;
        for (int i = 0; i < 1_000_000; i++) {
            Stream<String> p = WORDS.stream().filter(w -> { throw new AssertionError("실행되면 안 됨"); }).map(String::toUpperCase);
            if (p != null) built++;
        }
        System.out.printf("⑧ 최종 연산 없는 파이프라인 %,d개 조립 %.1f ms — filter는 한 번도 실행 안 됨%n", built, (System.nanoTime() - t0) / 1e6);
    }

    static void printChain(Stream<?> s) {
        try {
            Class<?> ap = Class.forName("java.util.stream.AbstractPipeline");
            Field prev = ap.getDeclaredField("previousStage"), depth = ap.getDeclaredField("depth"), used = ap.getDeclaredField("linkedOrConsumed");
            prev.setAccessible(true); depth.setAccessible(true); used.setAccessible(true);
            for (Object p = s; p != null; p = prev.get(p)) {
                String name = p.getClass().getName().replace("java.util.stream.", "");
                System.out.println("   depth " + depth.get(p) + "  " + name + "  (superclass " + p.getClass().getSuperclass().getSimpleName()
                        + ", linkedOrConsumed=" + used.get(p) + ")");
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.out.println("   (내부 필드를 읽으려면 --add-opens java.base/java.util.stream=ALL-UNNAMED 가 필요해요: " + e.getClass().getSimpleName() + ")");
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

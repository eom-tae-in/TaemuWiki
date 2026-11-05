import java.util.*;
import java.util.function.Consumer;
import java.util.stream.*;

/** 11-12 ⑨ — 크기를 거짓으로 알리는 Spliterator(SIZED인데 실제로는 덜 줌) */
public class LyingSize {
    static Spliterator<String> source(int promised, List<String> actual) {
        return new Spliterator<>() {
            int i = 0;
            public boolean tryAdvance(Consumer<? super String> a) { if (i >= actual.size()) return false; a.accept(actual.get(i++)); return true; }
            public Spliterator<String> trySplit() { return null; }
            public long estimateSize() { return promised; }          // "5개 줄게요"
            public int characteristics() { return ORDERED | SIZED; } // 크기를 정확히 안다고 약속
        };
    }

    public static void main(String[] args) {
        List<String> rows = List.of("r1", "r2", "r3");                 // 그사이 두 줄이 지워짐
        System.out.println("⑨ toList()  → " + attempt(() -> StreamSupport.stream(source(5, rows), false).toList()));
        System.out.println("   toArray() → " + attempt(() -> Arrays.toString(StreamSupport.stream(source(5, rows), false).toArray())));
        System.out.println("   count()   → " + attempt(() -> StreamSupport.stream(source(5, rows), false).count()) + "  (세지도 않고 약속한 5를 믿음)");
        System.out.println("   filter 뒤 toList() → " + attempt(() -> StreamSupport.stream(source(5, rows), false).filter(r -> true).toList()) + "  (SIZED가 지워져 멀쩡)");
    }

    static String attempt(java.util.function.Supplier<?> s) {
        try { return String.valueOf(s.get()); }
        catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
    }
}

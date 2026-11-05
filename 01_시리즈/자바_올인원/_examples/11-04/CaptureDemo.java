import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.*;
import java.util.stream.*;

/** 11-04 변수 캡처와 effectively final — ①~⑦ (⑧은 javap, ⑨는 errors/) */
public class CaptureDemo {
    int field = 10;

    Supplier<Integer> readField() { return () -> field; }          // 필드는 this를 통해 읽어요(복사 아님)

    static Supplier<String> makeGreeter() {
        String name = "kim";
        int count = 3;
        return () -> name.repeat(count);                            // 메서드가 끝나도 값은 람다 안에
    }

    public static void main(String[] args) {
        // ① 메서드가 끝난 뒤에도 캡처한 값은 살아 있어요
        Supplier<String> g = makeGreeter();
        System.out.println("① makeGreeter()가 끝난 뒤 실행 → " + g.get());

        // ② effectively final: 한 번만 대입되면 if/else로 나눠도 OK
        int limit;
        if (args.length > 0) limit = 1; else limit = 2;
        Predicate<Integer> small = v -> v < limit;
        System.out.println("② if/else로 한 번 대입된 limit=" + limit + " 캡처 → " + small.test(1));

        // ③ 향상된 for의 변수는 매 바퀴 새 변수(사실상 final), 전통 for의 i는 아님
        List<Runnable> tasks = new ArrayList<>();
        for (String s : List.of("a", "b", "c")) tasks.add(() -> System.out.print(s));
        for (int i = 0; i < 3; i++) { int j = i; tasks.add(() -> System.out.print(j)); }   // i 대신 복사본 j
        System.out.print("③ ");
        tasks.forEach(Runnable::run);
        System.out.println();

        // ④ 우회(배열·AtomicInteger)는 되지만, 병렬이면 배열 칸은 경쟁해요
        int wrong = 0, worst = Integer.MAX_VALUE;
        for (int t = 0; t < 20; t++) {
            int[] box = {0};
            AtomicInteger atomic = new AtomicInteger();
            IntStream.range(0, 1_000_000).parallel().forEach(v -> { box[0]++; atomic.incrementAndGet(); });
            if (box[0] != 1_000_000) wrong++;
            worst = Math.min(worst, box[0]);
            if (atomic.get() != 1_000_000) throw new AssertionError();
        }
        System.out.println("④ 병렬 100만 번 × 20회: 배열 칸 ++ 틀린 횟수 " + wrong + " (최소 " + String.format("%,d", worst) + ") · AtomicInteger는 매번 1,000,000 · count()는 " + IntStream.range(0, 1_000_000).parallel().count());

        // ⑤ 캡처하는 건 '변수의 값' — 참조라면 그 객체는 여전히 바뀔 수 있어요
        List<String> list = new ArrayList<>(List.of("x"));
        Supplier<Integer> size = () -> list.size();
        list.add("y");
        System.out.println("⑤ 람다를 만든 뒤 list.add → size.get() = " + size.get());

        // ⑥ 필드는 복사되지 않아요: 람다는 this를 붙잡고 매번 읽어요
        CaptureDemo obj = new CaptureDemo();
        Supplier<Integer> f = obj.readField();
        obj.field = 99;
        System.out.println("⑥ 람다를 만든 뒤 필드를 99로 → " + f.get());

        // ⑦ 캡처 없는 람다는 같은 객체를 재사용, 캡처하는 람다는 평가할 때마다 새 객체(구현 동작)
        Set<Object> plain = Collections.newSetFromMap(new IdentityHashMap<>()), capturing = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < 1000; i++) {
            Supplier<Integer> a = () -> 42;
            int k = i;
            Supplier<Integer> b = () -> k;
            plain.add(a); capturing.add(b);
        }
        System.out.println("⑦ 1000번 평가: 캡처 없는 람다 객체 " + plain.size() + "개 · 캡처하는 람다 객체 " + capturing.size() + "개");
    }
}

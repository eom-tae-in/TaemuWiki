import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-05 메서드 참조 4종 — ①~⑥ (⑦은 javap, ⑧은 errors/) */
public class MethodRefDemo {
    static int made = 0;
    static StringBuilder make() { made++; return new StringBuilder("sb"); }

    String greet(String who) { return "안녕, " + who; }

    public static void main(String[] args) {
        // ① 네 가지 모양
        Function<String, Integer> staticRef = Integer::parseInt;           // 정적 메서드
        String prefix = "답: ";
        Function<String, String> boundRef = prefix::concat;               // 특정 객체의 메서드
        Function<String, Integer> unboundRef = String::length;            // 임의 객체(첫 인자가 받는 쪽)
        Supplier<List<String>> ctorRef = ArrayList::new;                  // 생성자
        System.out.println("① " + staticRef.apply("42") + " · " + boundRef.apply("예") + " · " + unboundRef.apply("자바") + " · " + ctorRef.get());

        // ② 임의 객체 참조: 첫 매개변수가 메서드를 받는 쪽이 돼요
        List<String> names = new ArrayList<>(List.of("banana", "Apple", "cherry"));
        names.sort(String::compareToIgnoreCase);                           // (a, b) -> a.compareToIgnoreCase(b)
        BiFunction<String, String, Boolean> starts = String::startsWith;   // (s, p) -> s.startsWith(p)
        System.out.println("② sort(String::compareToIgnoreCase) → " + names + " / String::startsWith(\"자바\", \"자\") → " + starts.apply("자바", "자"));

        // ③ 받는 쪽 식은 참조를 만들 때 '한 번' 평가돼요
        Supplier<String> byRef = make()::toString;      // 여기서 make() 한 번
        Supplier<String> byLambda = () -> make().toString();
        int afterCreate = made;
        for (int i = 0; i < 3; i++) { byRef.get(); byLambda.get(); }
        System.out.println("③ 만든 직후 make() 호출 " + afterCreate + "번 → 각각 3번 실행 후 " + made + "번 (참조 쪽 1 + 람다 쪽 3)");

        // ④ null 받는 쪽: 메서드 참조는 만들 때, 람다는 부를 때 터져요
        String nothing = null;
        String whenRef = attempt(() -> { Supplier<Integer> s = nothing::length; return "만들기 성공"; });
        Supplier<Integer> lazy = () -> nothing.length();
        System.out.println("④ nothing::length 만들기 → " + whenRef + " / () -> nothing.length() 만들기 → 성공, 부르면 → " + attempt(lazy::get));

        // ⑤ 생성자·배열 생성자 참조
        Function<String, StringBuilder> sbNew = StringBuilder::new;        // StringBuilder(String)
        IntFunction<int[]> arrNew = int[]::new;
        String[] arr = Stream.of("x", "y").toArray(String[]::new);
        BiFunction<Integer, Float, HashMap<String, String>> mapNew = HashMap::new;   // HashMap(int, float)
        System.out.println("⑤ " + sbNew.apply("가").append("나") + " · int[]::new(3).length=" + arrNew.apply(3).length + " · toArray(String[]::new) → "
                + arr.getClass().getSimpleName() + Arrays.toString(arr) + " · HashMap::new(16, 0.75f) → " + mapNew.apply(16, 0.75f));

        // ⑥ this::·super:: 참조
        MethodRefDemo me = new MethodRefDemo();
        System.out.println("⑥ " + me.run());
    }

    String run() {
        Function<String, String> f = this::greet;
        Supplier<String> s = super::toString;          // Object.toString (재정의 무시)
        return f.apply("람다") + " / super::toString → " + s.get().replaceAll("@.*", "@…");
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}

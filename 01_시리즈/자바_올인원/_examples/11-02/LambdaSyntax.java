import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.*;

/** 11-02 람다 표현식 — ①~⑥ (⑦은 errors/ 폴더의 컴파일 오류 모음) */
public class LambdaSyntax {
    String name = "바깥 객체";

    static void run(Runnable r) { System.out.print("Runnable으로 "); r.run(); }
    static <T> void run(Supplier<T> s) { System.out.print("Supplier로 " + s.get() + " "); }

    void whoIsThis() {
        Runnable anon = new Runnable() {
            String name = "익명 객체";
            @Override public void run() { System.out.print("익명 클래스의 this.name=" + this.name); }
        };
        Runnable lambda = () -> System.out.print(" / 람다의 this.name=" + this.name);
        anon.run(); lambda.run(); System.out.println();
    }

    public static void main(String[] args) throws Exception {
        // ① 여러 모양
        Function<Integer, Integer> a = x -> x + 1;                    // 매개변수 하나, 괄호 생략
        BinaryOperator<Integer> b = (x, y) -> x * y;                  // 둘 이상은 괄호
        BiFunction<String, Integer, String> c = (String s, Integer n) -> s.repeat(n);   // 타입 명시
        BiFunction<String, Integer, String> d = (var s, var n) -> s.repeat(n);          // var(자바 11)
        Supplier<List<String>> e = () -> new ArrayList<>();           // 매개변수 없음
        Function<Integer, String> f = n -> {                          // 블록: return 필요
            if (n < 0) return "음수";
            return "0 이상";
        };
        System.out.println("① " + a.apply(1) + " " + b.apply(3, 4) + " " + c.apply("가", 3) + " " + d.apply("나", 2) + " " + e.get() + " " + f.apply(-5));

        // ② 같은 람다, 다른 타입 — 타입은 '꽂히는 자리'가 정해요
        Supplier<String> s1 = () -> "값";
        Callable<String> s2 = () -> "값";
        Object o = (Supplier<String>) () -> "값";                       // 캐스트도 타깃
        System.out.println("② " + s1.get() + " " + s2.call() + " / 클래스가 같나? " + (s1.getClass() == s2.getClass())
                + " / Supplier? " + (s1 instanceof Supplier) + " Callable? " + (s2 instanceof Callable) + " / 캐스트 → " + ((Supplier<?>) o).get());

        // ③ this는 람다가 아니라 바깥 객체
        new LambdaSyntax().whoIsThis();

        // ④ 오버로드: 값을 돌려주면 Supplier, 아니면 Runnable
        System.out.print("④ ");
        run(() -> 42);
        run(() -> System.out.print("출력만 "));
        System.out.println();

        // ⑤ 식 문장 람다는 void 쪽과 값 쪽에 모두 맞아요
        List<String> list = new ArrayList<>();
        Consumer<String> asConsumer = s -> list.add(s);               // add의 boolean을 버림
        Predicate<String> asPredicate = s -> list.add(s);             // add의 boolean을 씀
        asConsumer.accept("x");
        System.out.println("⑤ Consumer로 add → " + list + " / Predicate로 add → " + asPredicate.test("y") + " " + list);

        // ⑥ 쓰지 않는 매개변수는 _ (자바 22)
        BiFunction<String, Integer, String> firstOnly = (s, _) -> s;
        Map<String, Integer> m = new TreeMap<>(Map.of("a", 1, "b", 2));
        StringBuilder keys = new StringBuilder();
        m.forEach((k, _) -> keys.append(k));
        System.out.println("⑥ (s, _) -> s → " + firstOnly.apply("앞", 99) + " / forEach((k, _) -> …) → " + keys);
    }
}

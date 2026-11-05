import java.util.*;
import java.util.function.*;

/** 이름 없는 변수와 패턴 _ (JDK 22+) */
public class Unnamed {
    sealed interface Shape permits Circle, Square, Tri {}
    record Point(int x, int y) {}
    record Circle(Point c, double r) implements Shape {}
    record Square(Point c, double side) implements Shape {}
    record Tri(Point a, Point b, Point c) implements Shape {}

    // ① 패턴 안의 _ : 필요 없는 컴포넌트는 버려요
    static int xOf(Shape s) {
        return switch (s) {
            case Circle(Point(var x, _), _) -> x;      // y와 반지름은 관심 없음
            case Square(Point(var x, _), _) -> x;
            case Tri(Point(var x, _), _, _) -> x;
        };
    }

    // ② 여러 패턴을 한 case로 (패턴 변수가 없으니 가능)
    static String kind(Shape s) {
        return switch (s) {
            case Circle _, Square _ -> "중심이 있는 도형";
            case Tri _              -> "꼭짓점 셋";
        };
    }

    static int counter = 0;
    static int next() { return ++counter; }

    public static void main(String[] args) {
        System.out.println("① " + xOf(new Circle(new Point(7, 1), 2)) + " " + xOf(new Tri(new Point(5, 0), new Point(1, 1), new Point(2, 2))));
        System.out.println("② " + kind(new Square(new Point(0, 0), 1)) + " / " + kind(new Tri(null, null, null)));

        // ③ 패턴 밖의 _ : 선언은 해야 하지만 쓰지 않는 변수
        int total = 0;
        for (var _ : List.of("a", "b", "c")) total++;                    // 요소는 안 씀, 개수만
        System.out.println("③ for: " + total);

        BiFunction<String, Integer, String> firstOnly = (s, _) -> s;      // 람다의 안 쓰는 매개변수
        System.out.println("③ lambda: " + firstOnly.apply("앞", 99));

        try { Integer.parseInt("x"); }
        catch (NumberFormatException _) { System.out.println("③ catch: 숫자 아님"); }   // 예외 객체 안 씀

        int _ = next();                                                   // 부수 효과만 필요
        int _ = next();                                                   // 같은 범위에 _ 여러 개 OK
        System.out.println("③ local: counter=" + counter);

        Map<String, List<Integer>> m = new TreeMap<>();
        for (String w : List.of("b", "a", "b")) m.computeIfAbsent(w, _ -> new ArrayList<>()).add(1);
        System.out.println("③ computeIfAbsent: " + m);
    }
}

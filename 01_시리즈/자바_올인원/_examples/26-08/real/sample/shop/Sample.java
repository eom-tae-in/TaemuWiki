package shop;

import java.util.List;
import java.util.stream.Stream;

/** DexLab이 javac → D8로 바꿔 볼 표본 */
public class Sample {
    public sealed interface Shape permits Circle, Square { }
    public record Circle(int r) implements Shape { }
    public record Square(int side) implements Shape { }

    static int f(int a, int b, int c) { return a * b + c; }
    static Runnable lambda(int n) { return () -> System.out.println(n); }
    static String concat(String a, int b) { return a + ":" + b; }
    static int area(Shape s) { return switch (s) { case Circle c -> 3 * c.r() * c.r(); case Square q -> q.side() * q.side(); }; }
    static String recordText(Circle c) { return c.toString(); }

    static List<Integer> listOf() { return List.of(1, 2, 3); }             // 9
    static boolean isBlank(String s) { return s.isBlank(); }                 // 11
    static List<Integer> toList(Stream<Integer> s) { return s.toList(); }    // 16
    static int clamp(long v) { return Math.clamp(v, 0, 10); }                // 21
    static Integer getFirst(List<Integer> l) { return l.getFirst(); }        // 21
}

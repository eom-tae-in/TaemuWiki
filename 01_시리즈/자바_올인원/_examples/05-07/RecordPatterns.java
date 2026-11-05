import java.util.*;

/** 레코드 패턴: 검사 + 분해를 한 번에, 그리고 중첩 */
public class RecordPatterns {

    record Point(int x, int y) {}
    sealed interface Shape permits Circle, Rect, Line {}
    record Circle(Point center, double radius) implements Shape {}
    record Rect(Point topLeft, Point bottomRight) implements Shape {}
    record Line(Point from, Point to) implements Shape {}

    // ① instanceof + 레코드 패턴: 접근자를 부를 필요가 없어요
    static String where(Object o) {
        if (o instanceof Point(int x, int y)) return "점 (" + x + ", " + y + ")";
        return "점 아님";
    }

    // ② 중첩 패턴 + var: 모양 안의 점 안의 좌표까지 한 번에
    static double size(Shape s) {
        return switch (s) {
            case Circle(Point c, double r)                           -> Math.PI * r * r;
            case Rect(Point(var x1, var y1), Point(var x2, var y2))  -> Math.abs(x2 - x1) * Math.abs(y2 - y1);
            case Line(Point(var x1, var y1), Point(var x2, var y2))  -> Math.hypot(x2 - x1, y2 - y1);
        };
    }

    // ③ 가드와 함께: 원점을 지나는 선인지
    static String describe(Shape s) {
        return switch (s) {
            case Line(Point(var x, var y), Point p) when x == 0 && y == 0 -> "원점에서 " + p + "까지 선";
            case Line l                                                    -> "선";
            case Circle(var c, var r) when r == 0                          -> "점 원";
            case Circle c                                                  -> "원";
            case Rect r                                                    -> "사각형";
        };
    }

    // ④ 제네릭 레코드: 타입 인자 추론
    record Box<T>(T value) {}
    static String unbox(Box<? extends CharSequence> b) {
        return switch (b) {
            case Box(String s)  -> "문자열 상자: " + s;      // Box<…>(String s)로 추론
            case Box(var other) -> "다른 글자들: " + other;  // var → CharSequence
        };
    }

    public static void main(String[] args) {
        System.out.println("① " + where(new Point(3, 4)) + " / " + where("x"));
        List<Shape> shapes = List.of(new Circle(new Point(0, 0), 1), new Rect(new Point(0, 0), new Point(3, 2)),
                                     new Line(new Point(0, 0), new Point(3, 4)));
        for (Shape s : shapes) System.out.printf("② %-60s → %.2f%n", s, size(s));
        for (Shape s : shapes) System.out.println("③ " + describe(s));
        System.out.println("④ " + unbox(new Box<>("hi")) + " / " + unbox(new Box<>(new StringBuilder("sb"))));
    }
}

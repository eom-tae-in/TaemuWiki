import java.util.AbstractList;
import java.util.List;

/**
 * 04-12 실습 — 추상 클래스: 빈칸 있는 설계도, 템플릿 메서드, 골격 구현(AbstractList)
 *   java Abstracts.java
 */
public class Abstracts {
    // 빈칸(추상 메서드)이 있는 설계도
    static abstract class Shape {
        private final String name;
        protected Shape(String name) { this.name = name; }     // 추상 클래스도 생성자가 있음
        abstract double area();                                 // 몸통 없음: 자식이 반드시 채움
        String describe() { return name + " 넓이 " + String.format("%.2f", area()); }   // 공통 코드
    }
    static class Circle extends Shape {
        private final double r;
        Circle(double r) { super("원"); this.r = r; }
        @Override double area() { return Math.PI * r * r; }
    }
    static class Rect extends Shape {
        private final double w, h;
        Rect(double w, double h) { super("직사각형"); this.w = w; this.h = h; }
        @Override double area() { return w * h; }
    }

    // 템플릿 메서드: 순서는 부모가 정하고(final), 단계 일부는 자식이
    static abstract class Report {
        final String render() {                                // 재정의 금지: 뼈대 고정
            return header() + "\n" + body() + "\n" + footer();
        }
        private String header() { return "== " + title() + " =="; }
        private String footer() { return "-- 끝 --"; }
        protected abstract String title();                     // 훅 1
        protected abstract String body();                      // 훅 2
    }
    static class SalesReport extends Report {
        @Override protected String title() { return "매출 보고서"; }
        @Override protected String body()  { return "오늘 매출: 1,240,000원"; }
    }

    // 골격 구현: get과 size만 채우면 List의 나머지 수십 개 메서드가 따라옴
    static List<Integer> range(int from, int to) {
        return new AbstractList<>() {
            @Override public Integer get(int i) {
                if (i < 0 || i >= size()) throw new IndexOutOfBoundsException(i);
                return from + i;
            }
            @Override public int size() { return to - from; }
        };
    }

    public static void main(String[] args) {
        Shape[] shapes = { new Circle(1), new Rect(2, 3) };
        for (Shape s : shapes) System.out.println("  " + s.describe());
        Shape tri = new Shape("삼각형") {                      // 익명 하위 클래스로 즉석 구현
            @Override double area() { return 3 * 4 / 2.0; }
        };
        System.out.println("  " + tri.describe() + "   (클래스: " + tri.getClass().getName() + ")");

        System.out.println(new SalesReport().render());

        List<Integer> r = range(3, 8);
        System.out.println("  range(3, 8) = " + r + ", contains(5) = " + r.contains(5)
                + ", indexOf(7) = " + r.indexOf(7) + ", subList(1,3) = " + r.subList(1, 3));
    }
}

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 04-17 실습 — equals 계약(대칭성·추이성) 깨뜨리기
 *   java Contract.java
 */
public class Contract {
    // 대칭성 위반: 나는 String과 같다고 하지만, String은 나를 모른다
    static final class CaseInsensitive {
        final String s; CaseInsensitive(String s) { this.s = Objects.requireNonNull(s); }
        @Override public boolean equals(Object o) {
            if (o instanceof CaseInsensitive c) return s.equalsIgnoreCase(c.s);
            if (o instanceof String str) return s.equalsIgnoreCase(str);   // ❌ 다른 타입과 "같다"
            return false;
        }
        @Override public int hashCode() { return s.toLowerCase().hashCode(); }
    }

    // 추이성 위반: 상속으로 비교 필드를 추가
    static class Point {
        final int x, y; Point(int x, int y) { this.x = x; this.y = y; }
        @Override public boolean equals(Object o) { return o instanceof Point p && x == p.x && y == p.y; }
        @Override public int hashCode() { return Objects.hash(x, y); }
    }
    static class ColorPoint extends Point {
        final String color; ColorPoint(int x, int y, String c) { super(x, y); color = c; }
        @Override public boolean equals(Object o) {
            if (!(o instanceof Point)) return false;
            if (!(o instanceof ColorPoint cp)) return o.equals(this);          // 색 없는 점이면 색 무시하고 비교
            return super.equals(o) && color.equals(cp.color);
        }
    }

    public static void main(String[] args) {
        CaseInsensitive ci = new CaseInsensitive("Java");
        String s = "java";
        System.out.println("대칭성: ci.equals(s)=" + ci.equals(s) + ", s.equals(ci)=" + s.equals(ci));
        List<CaseInsensitive> list = new ArrayList<>(List.of(ci));
        System.out.println("  list.contains(s)=" + list.contains(s) + "   ← 구현에 따라 달라지는 결과 (JDK가 어느 쪽 equals를 부르느냐)");

        ColorPoint red = new ColorPoint(1, 2, "빨강");
        Point plain = new Point(1, 2);
        ColorPoint blue = new ColorPoint(1, 2, "파랑");
        System.out.println("추이성: red=plain? " + red.equals(plain) + ", plain=blue? " + plain.equals(blue) + ", red=blue? " + red.equals(blue));
    }
}

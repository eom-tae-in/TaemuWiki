import java.util.*;

/** @Override가 없으면: equals를 "재정의"한 줄 알았는데 "오버로딩"이었다 */
public class OverrideBug {
    static final class Point {
        final int x, y;
        Point(int x, int y) { this.x = x; this.y = y; }
        public boolean equals(Point o) { return o != null && x == o.x && y == o.y; }   // 매개변수가 Point!
        @Override public int hashCode() { return Objects.hash(x, y); }
    }
    public static void main(String[] args) {
        Point a = new Point(1, 2), b = new Point(1, 2);
        System.out.println("a.equals(b)            = " + a.equals(b));              // Point 버전 호출
        System.out.println("a.equals((Object) b)   = " + a.equals((Object) b));     // Object 버전 호출!
        Set<Point> set = new HashSet<>(List.of(a));
        System.out.println("set.contains(b)        = " + set.contains(b) + "   ← HashSet은 equals(Object)를 불러요");
    }
}

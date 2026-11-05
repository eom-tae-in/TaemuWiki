import java.math.BigDecimal;
import java.util.*;

/** HashMap·HashSet이 조용히 틀리는 경우들 */
public class Pitfalls {
    static final class Point {                       // 가변 키
        int x, y;
        Point(int x, int y) { this.x = x; this.y = y; }
        @Override public boolean equals(Object o) { return o instanceof Point p && p.x == x && p.y == y; }
        @Override public int hashCode() { return 31 * x + y; }
        @Override public String toString() { return "(" + x + "," + y + ")"; }
    }
    static final class Sku {                         // equals만 재정의하고 hashCode는 깜빡
        final String code;
        Sku(String code) { this.code = code; }
        @Override public boolean equals(Object o) { return o instanceof Sku s && s.code.equals(code); }
    }

    public static void main(String[] args) {
        // ① 넣은 뒤 키를 바꾸면 '유령 항목'
        Map<Point, String> shops = new HashMap<>();
        Point p = new Point(1, 2);
        shops.put(p, "본점");
        p.x = 9;                                                 // 키를 바꾼다
        System.out.println("① 키 변경 후: size=" + shops.size() + ", get(p)=" + shops.get(p) + ", get(new Point(1,2))=" + shops.get(new Point(1, 2))
                + ", keySet=" + shops.keySet() + ", containsKey(p)=" + shops.containsKey(p));
        p.x = 1;
        System.out.println("   다시 되돌리면: get(p)=" + shops.get(p));

        Set<Point> visited = new HashSet<>();
        Point q = new Point(0, 0); visited.add(q); q.y = 5;
        boolean has = visited.contains(q), removed = visited.remove(q);
        visited.add(q);                                          // 같은 객체를 한 번 더
        System.out.println("   HashSet에서: 바꾼 뒤 contains(q)=" + has + ", remove(q)=" + removed + ", 다시 add(q) → " + visited + " (같은 객체가 두 번!)");

        // ② equals만 재정의
        Set<Sku> skus = new HashSet<>();
        skus.add(new Sku("A-1")); skus.add(new Sku("A-1"));
        System.out.println("② equals만 재정의: size=" + skus.size() + ", contains(new Sku(\"A-1\"))=" + skus.contains(new Sku("A-1"))
                + ", 두 객체 equals=" + new Sku("A-1").equals(new Sku("A-1")));

        // ③ 키 타입이 다르면 절대 못 찾는다: Map<Long, …>에 int로 get
        Map<Long, String> orders = new HashMap<>();
        orders.put(42L, "주문42");
        int id = 42;
        System.out.println("③ Map<Long,…>.get(int 42) = " + orders.get(id) + ", get(42L) = " + orders.get((long) id)
                + ", Integer.valueOf(42).equals(42L) = " + Integer.valueOf(42).equals(42L));

        // ④ 배열 키는 내용이 아니라 '같은 객체'인지로 비교
        Map<int[], String> grid = new HashMap<>();
        grid.put(new int[]{1, 2}, "벽");
        System.out.println("④ 배열 키: get(new int[]{1,2}) = " + grid.get(new int[]{1, 2}) + " → 대신 List.of(1, 2)나 record를 키로: "
                + Map.of(List.of(1, 2), "벽").get(List.of(1, 2)));

        // ⑤ 숫자 키의 미묘한 같음
        Map<BigDecimal, String> price = new HashMap<>();
        price.put(new BigDecimal("1.0"), "A"); price.put(new BigDecimal("1.00"), "B");
        Map<Double, String> d = new HashMap<>();
        d.put(0.0, "영"); d.put(-0.0, "음의 영"); d.put(Double.NaN, "NaN");
        System.out.println("⑤ BigDecimal 1.0·1.00 → 키 " + price.size() + "개 / Double 0.0·-0.0 → " + d.get(0.0) + "·" + d.get(-0.0)
                + ", NaN으로 get → " + d.get(Double.NaN) + " (NaN == NaN은 " + (Double.NaN == Double.NaN) + ")");

        // ⑥ String의 해시 충돌은 쉽게 만들 수 있다
        System.out.println("⑥ \"Aa\".hashCode()=" + "Aa".hashCode() + ", \"BB\".hashCode()=" + "BB".hashCode()
                + ", \"AaAa\"·\"AaBB\"·\"BBAa\"·\"BBBB\" → " + "AaAa".hashCode() + " " + "AaBB".hashCode() + " " + "BBAa".hashCode() + " " + "BBBB".hashCode());
    }
}

import java.math.BigDecimal;
import java.util.*;

/**
 * 04-17 실습 — equals와 hashCode: 계약을 어기면 HashSet/HashMap에서 생기는 일
 *   java EqualsHash.java
 */
public class EqualsHash {
    static final class NoOverride { final int x, y; NoOverride(int x, int y) { this.x = x; this.y = y; } }

    static final class EqualsOnly {
        final int x, y; EqualsOnly(int x, int y) { this.x = x; this.y = y; }
        @Override public boolean equals(Object o) {
            return o instanceof EqualsOnly p && x == p.x && y == p.y;
        }   // hashCode는 깜빡!
    }

    static final class Good {
        final int x, y; Good(int x, int y) { this.x = x; this.y = y; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            return o instanceof Good p && x == p.x && y == p.y;
        }
        @Override public int hashCode() { return Objects.hash(x, y); }
    }

    static final class MutableKey {
        int x, y; MutableKey(int x, int y) { this.x = x; this.y = y; }
        @Override public boolean equals(Object o) { return o instanceof MutableKey p && x == p.x && y == p.y; }
        @Override public int hashCode() { return Objects.hash(x, y); }
    }

    record Point(int x, int y) {}                   // equals·hashCode·toString 자동

    // a와 b는 "내용이 같은" 서로 다른 객체
    static <T> String test(String label, T a, T b) {
        Set<T> one = new HashSet<>();
        one.add(a);
        boolean found = one.contains(b);               // a만 넣고, 내용이 같은 b로 찾기
        one.add(b);                                    // b도 넣으면 몇 개?
        return String.format("  %-11s a.equals(b)=%-5s 해시같음=%-5s contains(b)=%-5s add 두 번 뒤 size=%d",
                label, a.equals(b), a.hashCode() == b.hashCode(), found, one.size());
    }

    public static void main(String[] args) {
        System.out.println(test("NoOverride", new NoOverride(1, 2), new NoOverride(1, 2)));
        System.out.println(test("EqualsOnly", new EqualsOnly(1, 2), new EqualsOnly(1, 2)));
        System.out.println(test("Good", new Good(1, 2), new Good(1, 2)));
        System.out.println(test("record", new Point(1, 2), new Point(1, 2)));
        System.out.println("  Good(1,2).hashCode() = " + new Good(1, 2).hashCode() + ", record Point(1,2).hashCode() = " + new Point(1, 2).hashCode());

        // 가변 키: 넣은 뒤 바꾸면 찾을 수 없다
        Map<MutableKey, String> map = new HashMap<>();
        MutableKey k = new MutableKey(1, 2);
        map.put(k, "보물");
        k.x = 5;                                        // 키를 바꿈!
        System.out.println("  가변 키 변경 후: get(k)=" + map.get(k) + ", get(new(1,2))=" + map.get(new MutableKey(1, 2))
                + ", size=" + map.size() + ", containsValue(보물)=" + map.containsValue("보물"));

        // 충돌: 해시가 같아도 equals로 구별
        System.out.println("  \"Aa\".hashCode()=" + "Aa".hashCode() + ", \"BB\".hashCode()=" + "BB".hashCode()
                + " → 같은 칸이어도 Map.get 정상: " + new HashMap<>(Map.of("Aa", 1, "BB", 2)).get("BB"));

        // double: == 와 equals가 다르게 답하는 경우
        System.out.println("  0.0 == -0.0 → " + (0.0 == -0.0) + ", Double.valueOf(0.0).equals(-0.0) → " + Double.valueOf(0.0).equals(-0.0));
        System.out.println("  NaN == NaN → " + (Double.NaN == Double.NaN) + ", Double.valueOf(NaN).equals(NaN) → " + Double.valueOf(Double.NaN).equals(Double.NaN));

        // BigDecimal: equals는 scale까지, compareTo는 값만
        BigDecimal one = new BigDecimal("1.0"), oneOO = new BigDecimal("1.00");
        System.out.println("  1.0 equals 1.00 → " + one.equals(oneOO) + ", compareTo → " + one.compareTo(oneOO)
                + ", HashSet 크기 " + new HashSet<>(List.of(one, oneOO)).size() + " vs TreeSet 크기 " + new TreeSet<>(List.of(one, oneOO)).size());
    }
}

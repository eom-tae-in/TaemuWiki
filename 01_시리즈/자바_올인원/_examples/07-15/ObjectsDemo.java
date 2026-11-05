import java.util.*;

/** java.util.Objects: null에 안전한 유틸 */
public class ObjectsDemo {
    record Point(int x, int y) {
        Point { /* 컴팩트 생성자에서 검증은 보통 requireNonNull */ }
        static Point of(Integer x, Integer y) {
            return new Point(Objects.requireNonNull(x, "x는 null일 수 없어요"), Objects.requireNonNull(y, "y"));
        }
    }

    public static void main(String[] args) {
        System.out.println("① equals(null,null)=" + Objects.equals(null, null) + ", equals(\"a\",null)=" + Objects.equals("a", null)
                + ", equals(\"a\",\"a\")=" + Objects.equals("a", "a"));
        System.out.println("② hashCode(null)=" + Objects.hashCode(null) + ", hash(1,\"a\")=" + Objects.hash(1, "a")
                + ", toString(null,\"기본\")=" + Objects.toString(null, "기본"));
        System.out.println("③ requireNonNullElse(null, 0)=" + Objects.requireNonNullElse(null, 0)
                + ", isNull(null)=" + Objects.isNull(null) + ", nonNull(1)=" + Objects.nonNull(1));
        System.out.println("④ Objects.equals는 순서 안전: null.equals는 NPE지만 Objects.equals(null,\"a\")=" + Objects.equals(null, "a"));

        try { Point.of(1, null); } catch (NullPointerException e) { System.out.println("⑤ requireNonNull: " + e.getMessage()); }

        // 인덱스 검사
        int[] arr = new int[5];
        System.out.println("⑥ checkIndex(3, 5)=" + Objects.checkIndex(3, 5));
        try { Objects.checkIndex(5, 5); } catch (IndexOutOfBoundsException e) { System.out.println("   checkIndex(5, 5): " + e.getMessage()); }

        // requireNonNullElseGet: 기본값을 '필요할 때만' 계산
        System.out.println("⑦ requireNonNullElseGet(\"x\", …) = " + Objects.requireNonNullElseGet("x", () -> { System.out.print("(공급자 호출 안 됨)"); return "기본"; }));
    }
}

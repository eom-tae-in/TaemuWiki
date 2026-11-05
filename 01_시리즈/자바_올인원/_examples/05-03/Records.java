import java.lang.reflect.RecordComponent;
import java.util.*;

/**
 * 05-03 실습 — record: 자동 생성되는 것들, 간결 생성자, 추가 생성자, 배열 컴포넌트 함정, 리플렉션
 *   java Records.java
 */
public class Records {
    record Point(int x, int y) {
        static final Point ORIGIN = new Point(0, 0);            // static 필드·메서드 OK
        Point moveBy(int dx, int dy) { return new Point(x + dx, y + dy); }   // 인스턴스 메서드 OK
        double distance() { return Math.hypot(x, y); }
    }

    record Email(String value) {
        Email {                                                 // 간결 생성자: 매개변수 목록 없음
            Objects.requireNonNull(value, "이메일은 필수");
            value = value.strip().toLowerCase(Locale.ROOT);     // 정규화: 필드가 아니라 매개변수를 바꿈
            if (!value.contains("@")) throw new IllegalArgumentException("형식 오류: " + value);
        }                                                       // 끝에서 this.value = value 가 자동으로
    }

    record Range(int lo, int hi) {
        Range {
            if (lo > hi) throw new IllegalArgumentException(lo + " > " + hi);
        }
        Range(int single) { this(single, single); }             // 추가 생성자는 반드시 표준 생성자로 위임
    }

    record Bag(String name, int[] items) {}                      // 배열 컴포넌트

    public static void main(String[] args) {
        Point p = new Point(3, 4);
        System.out.println(p + " x()=" + p.x() + " distance=" + p.distance() + " moveBy → " + p.moveBy(1, 1));
        System.out.println("equals: " + p.equals(new Point(3, 4)) + ", hashCode 같음: " + (p.hashCode() == new Point(3, 4).hashCode()));

        System.out.println(new Email("  TaeIn@Example.COM "));
        try { new Email("no-at-sign"); } catch (IllegalArgumentException e) { System.out.println("Email 검증 → " + e.getMessage()); }
        System.out.println(new Range(5) + ", " + new Range(1, 3));

        Bag a = new Bag("가방", new int[] {1, 2}), b = new Bag("가방", new int[] {1, 2});
        System.out.println("배열 컴포넌트: a.equals(b) = " + a.equals(b) + "   ← 배열은 == 로 비교됨, toString = " + a);

        System.out.println("isRecord = " + Point.class.isRecord() + ", 부모 = " + Point.class.getSuperclass().getName());
        for (RecordComponent rc : Point.class.getRecordComponents())
            System.out.println("  컴포넌트 " + rc.getName() + " : " + rc.getType() + " (접근자 " + rc.getAccessor().getName() + "())");
    }
}

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 04-15 실습 — final의 네 얼굴과 "사실상 final", 그리고 final ≠ 불변
 *   java Finals.java
 */
public class Finals {
    static final int MAX = 3;                          // 상수 변수: 값이 쓰는 쪽에 박힘
    static final List<String> NAMES = new ArrayList<>();   // final 참조 ≠ 불변 객체

    static final class Money {                         // final 클래스: 상속 금지
        private final long amount;                     // final 필드: 생성자에서 정확히 한 번
        Money(long amount) { this.amount = amount; }
        long amount() { return amount; }
    }

    static class Base {
        final String id() { return "Base.id"; }        // final 메서드: 재정의 금지
    }

    static class Holder { private final int value = Integer.parseInt("7"); }   // 상수 아님(실행해서 결정)

    public static void main(String[] args) throws Exception {
        NAMES.add("final 리스트에 추가");                  // OK: 변수는 고정, 내용은 가변
        System.out.println("  NAMES = " + NAMES);

        int counter = 0;                               // 한 번도 안 바뀌면 "사실상 final"
        String greeting = "안녕";
        Supplier<String> s = () -> greeting + " " + counter;   // 람다는 사실상 final만 캡처
        System.out.println("  람다: " + s.get());

        List<Supplier<Integer>> list = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            final int copy = i;                        // 반복마다 새 변수 → 캡처 가능
            list.add(() -> copy * 10);
        }
        System.out.print("  반복문 캡처: ");
        for (Supplier<Integer> sup : list) System.out.print(sup.get() + " ");
        System.out.println();

        // 리플렉션으로 final 인스턴스 필드 바꾸기 (JDK 25: 허용, 26+: 경고 → 언젠가 금지)
        Money m = new Money(1_000);
        Field f = Money.class.getDeclaredField("amount");
        f.setAccessible(true);
        f.setLong(m, 999_999);
        System.out.println("  리플렉션 후 Money.amount = " + m.amount());

        Field c = Finals.class.getDeclaredField("MAX");
        c.setAccessible(true);
        try { c.setInt(null, 100); }
        catch (IllegalAccessException e) { System.out.println("  static final 수정 → " + e.getClass().getSimpleName()); }
    }
}

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 04-19 실습 — 중첩 클래스 4종
 *   javac -d out Nested.java && java -cp out Nested && ls out
 */
public class Nested {
    private int count = 10;
    private static int created = 0;

    static class StaticNested {                           // ① static 중첩: 바깥 객체 없이
        int read() { return created; }                    //   바깥의 static 멤버만 바로 사용
    }
    class Inner {                                         // ② 내부 클래스: 바깥 객체에 묶임
        int count = 99;
        int read() { return count + Nested.this.count; }  //   바깥 인스턴스 필드도 사용 (가려졌으면 Nested.this.)
    }

    Supplier<String> makeLocal(String prefix) {
        int base = 100;                                   // 사실상 final
        class Local implements Supplier<String> {         // ③ 지역 클래스: 메서드 안에서만
            public String get() { return prefix + (base + count); }
        }
        return new Local();
    }

    Runnable makeAnonymous() {
        return new Runnable() {                           // ④ 익명 클래스: 이름 없이 한 번만
            @Override public void run() { System.out.println("  익명: count = " + count); }
        };
    }

    public static void main(String[] args) {
        System.out.println("  ① " + new StaticNested().read());
        Nested outer = new Nested();
        Nested.Inner in = outer.new Inner();             // 바깥 객체가 있어야 만들 수 있음
        System.out.println("  ② " + in.read());
        System.out.println("  ③ " + outer.makeLocal("지역: ").get());
        outer.makeAnonymous().run();
        Runnable lambda = () -> System.out.println("  람다: 바깥 객체를 안 쓰면 붙잡지 않음");
        lambda.run();

        for (Class<?> c : List.of(StaticNested.class, Inner.class, outer.makeLocal("").getClass(), outer.makeAnonymous().getClass())) {
            System.out.printf("  %-22s 바깥 참조 필드: %s%n", c.getName(),
                    java.util.Arrays.stream(c.getDeclaredFields()).filter(f -> f.isSynthetic()).map(f -> f.getName()).toList());
        }
        System.out.println("  nest host of Inner = " + Inner.class.getNestHost().getSimpleName()
                + ", nest members = " + java.util.Arrays.stream(Nested.class.getNestMembers()).map(Class::getSimpleName).toList());
    }
}

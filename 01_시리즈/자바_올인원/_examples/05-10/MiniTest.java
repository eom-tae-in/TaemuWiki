import java.lang.annotation.*;
import java.lang.reflect.*;
import java.util.*;

/** 직접 만든 어노테이션 + 리플렉션 = 아주 작은 테스트 프레임워크 */
public class MiniTest {

    // ① 어노테이션 정의: 요소(element)와 기본값
    @Retention(RetentionPolicy.RUNTIME)       // 실행 중에 읽을 거라 RUNTIME
    @Target(ElementType.METHOD)               // 메서드에만 붙일 수 있음
    @interface Test {
        String value() default "";            // 이름이 value면 @Test("설명")처럼 줄여 쓸 수 있음
        Class<? extends Throwable> expected() default None.class;
        final class None extends Throwable {}
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Skip { String reason(); }      // 기본값이 없으면 쓸 때 반드시 적어야 함

    // ② 테스트 대상
    static class CalculatorTest {
        @Test("더하기")            void add()        { check(1 + 1 == 2); }
        @Test("일부러 실패")        void wrong()      { check(2 * 2 == 5); }
        @Test(value = "0으로 나누기", expected = ArithmeticException.class)
                                   void divZero()    { int x = 1 / 0; }
        @Test @Skip(reason = "아직 구현 안 됨") void todo() { throw new UnsupportedOperationException(); }
                                   void helper()     { }   // 어노테이션이 없으니 실행 안 됨
        static void check(boolean ok) { if (!ok) throw new AssertionError("기대와 다름"); }
    }

    // ③ 프레임워크: 어노테이션을 "읽어서" 행동을 정함
    public static void main(String[] args) throws Exception {
        Object target = CalculatorTest.class.getDeclaredConstructor().newInstance();
        List<Method> methods = new ArrayList<>(List.of(CalculatorTest.class.getDeclaredMethods()));
        methods.sort(Comparator.comparing(Method::getName));
        int pass = 0, fail = 0, skip = 0;
        for (Method m : methods) {
            Test t = m.getAnnotation(Test.class);
            if (t == null) continue;
            String name = t.value().isEmpty() ? m.getName() : t.value();
            if (m.getAnnotation(Skip.class) instanceof Skip s) {
                System.out.println("  ⏭  " + name + " — 건너뜀: " + s.reason()); skip++; continue;
            }
            try {
                m.invoke(target);
                if (t.expected() != Test.None.class) { System.out.println("  ❌ " + name + " — 예외가 안 남"); fail++; }
                else { System.out.println("  ✅ " + name); pass++; }
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (t.expected().isInstance(cause)) { System.out.println("  ✅ " + name + " (기대한 " + cause.getClass().getSimpleName() + ")"); pass++; }
                else { System.out.println("  ❌ " + name + " — " + cause); fail++; }
            }
        }
        System.out.printf("결과: 통과 %d, 실패 %d, 건너뜀 %d%n", pass, fail, skip);

        // ④ 어노테이션 객체의 정체
        Test sample = CalculatorTest.class.getDeclaredMethod("add").getAnnotation(Test.class);
        System.out.println("어노테이션 객체 클래스: " + sample.getClass().getName()
            + ", 동적 프록시? " + java.lang.reflect.Proxy.isProxyClass(sample.getClass())
            + ", Test 구현? " + (sample instanceof Test) + ", annotationType = " + sample.annotationType().getSimpleName());
        System.out.println("toString: " + sample);
    }
}

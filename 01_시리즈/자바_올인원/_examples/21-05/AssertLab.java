import java.util.*;
import java.util.function.Function;

import static org.hamcrest.CoreMatchers.*;

/**
 * 21-05 AssertJ — 실패 메시지의 품질, 그리고 AssertJ 식 "유창한 단언"을 직접 만들어 보기
 *   ① 같은 실패, 네 가지 단언의 메시지   ② 미니 AssertJ: 자기 타입 제네릭과 체이닝   ③ 함정: 단언 없는 assertThat, 늦게 붙인 as()
 *   ④ 소프트 단언   ⑤ extracting으로 목록의 필드 비교
 *   java -cp "junit-4.13.2.jar:hamcrest-core-1.3.jar" -Dstdout.encoding=UTF-8 AssertLab.java
 */
public class AssertLab {
    record Order(String id, String status, long amount) { }

    // ── 미니 AssertJ ─────────────────────────────────────
    // AbstractAssert<SELF, ACTUAL>: 메서드가 SELF를 돌려줘서 하위 타입의 메서드를 계속 이어 부를 수 있음
    static abstract class AbstractAssert<SELF extends AbstractAssert<SELF, A>, A> {
        final A actual; String description;
        @SuppressWarnings("unchecked") final SELF self = (SELF) this;
        AbstractAssert(A actual) { this.actual = actual; }
        SELF as(String d) { description = d; return self; }
        SELF isEqualTo(Object expected) {
            if (!Objects.equals(actual, expected)) fail("expected: " + show(expected) + "\n but was: " + show(actual));
            return self;
        }
        SELF isNotNull() { if (actual == null) fail("expected: not null"); return self; }
        void fail(String msg) { throw new AssertionError((description == null ? "" : "[" + description + "] ") + msg); }
        static String show(Object o) { return o instanceof String s ? "\"" + s + "\"" : String.valueOf(o); }
    }
    static final class StringAssert extends AbstractAssert<StringAssert, String> {
        StringAssert(String a) { super(a); }
        StringAssert startsWith(String p) { if (actual == null || !actual.startsWith(p)) fail("expected " + show(actual) + "\n to start with " + show(p)); return this; }
        StringAssert contains(String p) { if (actual == null || !actual.contains(p)) fail("expected " + show(actual) + "\n to contain " + show(p)); return this; }
    }
    static final class LongAssert extends AbstractAssert<LongAssert, Long> {
        LongAssert(Long a) { super(a); }
        LongAssert isBetween(long lo, long hi) { if (actual < lo || actual > hi) fail("expected " + actual + " to be between [" + lo + ", " + hi + "]"); return this; }
    }
    static final class ListAssert<E> extends AbstractAssert<ListAssert<E>, List<E>> {
        ListAssert(List<E> a) { super(a); }
        ListAssert<E> hasSize(int n) { if (actual.size() != n) fail("expected size: " + n + " but was: " + actual.size() + " in:\n " + actual); return this; }
        @SafeVarargs final ListAssert<E> containsExactly(E... es) {
            if (!actual.equals(List.of(es))) fail("expected exactly (in order):\n " + List.of(es) + "\n but was:\n " + actual);
            return this;
        }
        <R> ListAssert<R> extracting(Function<E, R> f) { return new ListAssert<>(actual.stream().map(f).toList()); }
    }
    static StringAssert assertThat(String a) { return new StringAssert(a); }
    static LongAssert assertThat(long a) { return new LongAssert(a); }
    static <E> ListAssert<E> assertThat(List<E> a) { return new ListAssert<>(a); }

    // 소프트 단언: 실패를 모아 두었다가 마지막에 한꺼번에
    static final class Soft {
        final List<String> errors = new ArrayList<>();
        void check(Runnable r) { try { r.run(); } catch (AssertionError e) { errors.add(e.getMessage()); } }
        void assertAll() { if (!errors.isEmpty()) throw new AssertionError(errors.size() + " 개 실패:\n" + String.join("\n---\n", errors)); }
    }

    static String messageOf(Runnable r) {
        try { r.run(); return "(통과)"; }
        catch (AssertionError e) { return String.valueOf(e.getMessage()).replace("\n", "⏎"); }
    }

    public static void main(String[] a) {
        List<String> cart = List.of("책", "펜");
        System.out.println("① 같은 실패(장바구니에 '노트'가 없음), 네 가지 단언");
        System.out.println("   JUnit assertTrue      : " + messageOf(() -> org.junit.Assert.assertTrue(cart.contains("노트"))));
        System.out.println("   JUnit assertEquals    : " + messageOf(() -> org.junit.Assert.assertEquals(true, cart.contains("노트"))));
        System.out.println("   Hamcrest assertThat   : " + messageOf(() -> org.hamcrest.MatcherAssert.assertThat(cart, hasItem("노트"))));   // JUnit 4.13의 Assert.assertThat은 폐기 예고
        System.out.println("   미니 AssertJ          : " + messageOf(() -> assertThat(cart).containsExactly("책", "펜", "노트")));

        System.out.println("\n② 체이닝 — 메서드마다 자기 타입(SELF)을 돌려줘서 이어 쓰기");
        Order o = new Order("A-17", "PAID", 9_000);
        System.out.println("   " + messageOf(() -> assertThat(o.id()).isNotNull().startsWith("A-").contains("17")));
        System.out.println("   " + messageOf(() -> assertThat(o.amount()).as("결제 금액").isBetween(1, 5_000)));

        System.out.println("\n③ 함정 두 가지");
        System.out.println("   단언 없는 assertThat(o.status())   : " + messageOf(() -> assertThat(o.status())));
        System.out.println("   as()를 단언 뒤에 붙이면           : " + messageOf(() -> assertThat(o.status()).isEqualTo("REFUNDED").as("주문 상태")));
        System.out.println("   as()를 단언 앞에 붙이면           : " + messageOf(() -> assertThat(o.status()).as("주문 상태").isEqualTo("REFUNDED")));

        System.out.println("\n④ 소프트 단언 — 세 필드 중 둘이 틀림");
        System.out.println("   일반(첫 실패에서 멈춤): " + messageOf(() -> {
            assertThat(o.id()).as("id").isEqualTo("A-18");
            assertThat(o.status()).as("status").isEqualTo("PAID");
            assertThat(o.amount()).as("amount").isEqualTo(9_500L);
        }));
        System.out.println("   소프트(모아서 보고):    " + messageOf(() -> {
            Soft s = new Soft();
            s.check(() -> assertThat(o.id()).as("id").isEqualTo("A-18"));
            s.check(() -> assertThat(o.status()).as("status").isEqualTo("PAID"));
            s.check(() -> assertThat(o.amount()).as("amount").isEqualTo(9_500L));
            s.assertAll();
        }));

        System.out.println("\n⑤ extracting — 주문 목록에서 상태만 뽑아 비교");
        List<Order> orders = List.of(new Order("A-1", "PAID", 100), new Order("A-2", "CANCELLED", 200), new Order("A-3", "PAID", 300));
        System.out.println("   " + messageOf(() -> assertThat(orders).hasSize(3).extracting(Order::status).containsExactly("PAID", "PAID", "PAID")));
    }
}

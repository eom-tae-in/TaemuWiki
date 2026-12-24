package shop;

import org.assertj.core.api.*;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

/** 진짜 AssertJ로 3·5절의 예시를 돌리고 실패 메시지를 그대로 찍는다. 실행: mvn -q test-compile exec:exec */
public class AssertjLab {
    record Order(String id, long amount, String status) { }
    /** equals가 없는 DTO */
    static class Dto {
        final String id; final String name; final BigDecimal price;
        Dto(String id, String name, String price) { this.id = id; this.name = name; this.price = new BigDecimal(price); }
    }
    static long finalPrice(long p) { if (p < 0) throw new IllegalArgumentException("가격은 0 이상"); return p; }

    static void show(String label, Runnable r) {
        try { r.run(); System.out.println(label + " → (통과)"); }
        catch (AssertionError | RuntimeException e) {
            System.out.println(label + " → " + e.getClass().getSimpleName());
            e.getMessage().strip().lines().filter(l -> !l.isBlank()).limit(16).forEach(l -> System.out.println("    | " + l));
        }
    }

    public static void main(String[] args) {
        Order order = new Order("A-17", 9_000, "PAID");
        List<Order> orders = List.of(order, new Order("A-18", 50, "CANCELLED"), new Order("A-19", 700, "PAID"));
        List<String> cart = List.of("책", "펜");

        System.out.println("⑥ 3절의 문법 — 통과하는 것들");
        show("문자열 체이닝", () -> assertThat(order.id()).isNotNull().startsWith("A-").hasSize(4));
        show("순서 무관", () -> assertThat(cart).containsExactlyInAnyOrder("펜", "책"));
        show("filteredOn", () -> assertThat(orders).filteredOn(o -> o.amount() > 100).hasSize(2));
        show("isCloseTo", () -> assertThat(0.1 + 0.2).isCloseTo(0.3, within(1e-9)));
        show("long 실제값 isEqualTo(int 9000)", () -> assertThat(order.amount()).isEqualTo(9000));
        show("예외", () -> assertThatThrownBy(() -> finalPrice(-1)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("0 이상"));

        System.out.println("\n⑦ 실패 메시지");
        show("as() 앞", () -> assertThat(order.amount()).as("결제 금액").isBetween(1L, 5_000L));
        show("as() 뒤", () -> assertThat(order.status()).isEqualTo("REFUNDED").as("주문 상태"));
        show("containsExactly", () -> assertThat(cart).containsExactly("책", "노트"));
        show("extracting", () -> assertThat(orders).extracting(Order::status).containsOnly("PAID"));
        show("예외가 안 남", () -> assertThatThrownBy(() -> finalPrice(1)));
        show("0.1 + 0.2 isEqualTo 0.3", () -> assertThat(0.1 + 0.2).isEqualTo(0.3));

        System.out.println("\n⑧ equals 없는 객체와 BigDecimal");
        Dto a = new Dto("1", "책", "1.0"), b = new Dto("2", "책", "1.0"), c = new Dto("1", "펜", "1.00");
        show("isEqualTo", () -> assertThat(a).isEqualTo(new Dto("1", "책", "1.0")));
        show("재귀 비교, id 무시", () -> assertThat(a).usingRecursiveComparison().ignoringFields("id").isEqualTo(b));
        show("재귀 비교, 다른 필드", () -> assertThat(a).usingRecursiveComparison().isEqualTo(c));
        show("재귀 비교, BigDecimal은 compareTo로", () -> assertThat(a).usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class).isEqualTo(c));
        show("BigDecimal isEqualTo", () -> assertThat(new BigDecimal("1.0")).isEqualTo(new BigDecimal("1.00")));
        show("BigDecimal isEqualByComparingTo", () -> assertThat(new BigDecimal("1.0")).isEqualByComparingTo("1.00"));

        System.out.println("\n⑨ 단언을 안 부르면 / 소프트 단언");
        show("assertThat(x)만", () -> assertThat(order.status()));
        show("assertSoftly", () -> SoftAssertions.assertSoftly(s -> {
            s.assertThat(order.id()).as("id").isEqualTo("A-18");
            s.assertThat(order.amount()).as("amount").isEqualTo(9_500L);
            s.assertThat(order.status()).as("status").isEqualTo("PAID");
        }));
        show("assertAll()을 잊은 SoftAssertions", () -> { var s = new SoftAssertions(); s.assertThat(order.id()).isEqualTo("A-18"); });
        System.out.println("assertThat 오버로드 수: " + Arrays.stream(Assertions.class.getMethods()).filter(m -> m.getName().equals("assertThat")).count());
        System.out.println("assertThat(\"\")의 타입: " + assertThat("").getClass().getSimpleName() + ", 부모들: " + parents(assertThat("").getClass()));
    }
    static String parents(Class<?> c) { var l = new ArrayList<String>(); for (c = c.getSuperclass(); c != Object.class; c = c.getSuperclass()) l.add(c.getSimpleName()); return String.join(" → ", l); }
}

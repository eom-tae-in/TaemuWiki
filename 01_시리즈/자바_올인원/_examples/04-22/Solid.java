import java.util.ArrayList;
import java.util.List;

/**
 * 04-22 실습 — SOLID를 코드로: OCP(할인 정책), LSP(정사각형 함정), ISP(뚱뚱한 인터페이스), DIP(가짜 결제로 테스트)
 *   java Solid.java
 */
public class Solid {
    // ── OCP: 새 할인이 생겨도 계산 코드는 그대로 ─────────────────────────
    interface DiscountPolicy { long discount(long price); }
    record NoDiscount() implements DiscountPolicy { public long discount(long p) { return 0; } }
    record RateDiscount(int percent) implements DiscountPolicy { public long discount(long p) { return p * percent / 100; } }
    record FixedDiscount(long amount) implements DiscountPolicy { public long discount(long p) { return Math.min(p, amount); } }
    static long checkout(long price, DiscountPolicy policy) { return price - policy.discount(price); }   // 닫혀 있음

    // ── LSP: 정사각형은 직사각형의 "한 종류"일까? ──────────────────────
    static class Rectangle {
        protected int w, h;
        void setWidth(int w) { this.w = w; }
        void setHeight(int h) { this.h = h; }
        int area() { return w * h; }
    }
    static class Square extends Rectangle {               // 수학적으론 is-a…
        @Override void setWidth(int w) { this.w = w; this.h = w; }
        @Override void setHeight(int h) { this.w = h; this.h = h; }
    }
    static String resizeCheck(Rectangle r) {             // 직사각형을 믿고 짠 코드
        r.setWidth(5);
        r.setHeight(4);
        return r.getClass().getSimpleName() + ": 넓이 기대 20, 실제 " + r.area();
    }

    // ── ISP: 다 하는 인터페이스를 억지로 구현 ──────────────────────────
    interface AllInOne { void print(String d); void scan(); void fax(String to); }
    static class CheapPrinter implements AllInOne {
        public void print(String d) { System.out.println("  인쇄: " + d); }
        public void scan() { throw new UnsupportedOperationException("스캔 못 함"); }
        public void fax(String to) { throw new UnsupportedOperationException("팩스 못 함"); }
    }

    // ── DIP: 고수준 정책(주문)이 저수준 세부(결제사 SDK)가 아니라 추상에 의존 ──
    interface PaymentGateway { boolean pay(String orderId, long amount); }
    static final class OrderService {
        private final PaymentGateway gateway;              // 추상에 의존, 생성자로 주입
        OrderService(PaymentGateway gateway) { this.gateway = gateway; }
        String place(String orderId, long amount) { return gateway.pay(orderId, amount) ? "주문 완료" : "결제 실패"; }
    }
    static final class FakeGateway implements PaymentGateway {   // 테스트용 가짜: 네트워크 없이
        final List<String> calls = new ArrayList<>();
        public boolean pay(String id, long amt) { calls.add(id + ":" + amt); return amt <= 100_000; }
    }

    public static void main(String[] args) {
        System.out.println("OCP: " + checkout(20_000, new NoDiscount()) + " / " + checkout(20_000, new RateDiscount(10))
                + " / " + checkout(20_000, new FixedDiscount(3_000)));

        System.out.println("LSP: " + resizeCheck(new Rectangle()) + "  |  " + resizeCheck(new Square()));

        AllInOne m = new CheapPrinter();
        m.print("계약서");
        try { m.scan(); } catch (UnsupportedOperationException e) { System.out.println("ISP: scan() → " + e.getMessage()); }
        try { List.of(1, 2).add(3); } catch (UnsupportedOperationException e) { System.out.println("     (JDK의 List.of(...).add도 같은 예외: \"선택적 연산\")"); }

        FakeGateway fake = new FakeGateway();
        OrderService svc = new OrderService(fake);
        System.out.println("DIP: " + svc.place("A-1", 50_000) + ", " + svc.place("A-2", 500_000) + ", 호출 기록 " + fake.calls);
    }
}

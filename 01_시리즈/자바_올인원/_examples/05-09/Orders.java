import java.time.Instant;
import java.util.*;

/** 데이터 지향 모델: 상태마다 딱 필요한 데이터만 가진 record + sealed + 패턴 switch */
public class Orders {

    // ── 데이터: 상태마다 "딱 그 데이터만" ───────────────────────────
    sealed interface OrderState permits Pending, Paid, Shipped, Cancelled {}
    record Pending() implements OrderState {}
    record Paid(Instant paidAt) implements OrderState {
        Paid { Objects.requireNonNull(paidAt); }
    }
    record Shipped(Instant paidAt, String trackingNo) implements OrderState {
        Shipped {
            Objects.requireNonNull(paidAt);
            if (trackingNo == null || trackingNo.isBlank()) throw new IllegalArgumentException("송장 번호 필요");
        }
    }
    record Cancelled(String reason, Refund refund) implements OrderState {
        Cancelled { Objects.requireNonNull(reason); Objects.requireNonNull(refund); }
    }
    // 취소 안에서도 "결제 전 취소"와 "결제 후 취소(환불 필요)"를 타입으로 나눠요
    sealed interface Refund permits NoRefund, RefundDue {}
    record NoRefund() implements Refund {}
    record RefundDue(Instant paidAt) implements Refund {}

    record Order(long id, long amount, OrderState state) {
        Order withState(OrderState s) { return new Order(id, amount, s); }   // 불변: 새 객체로
    }

    // ── 경계에서 검증: 결과 타입 ────────────────────────────────────
    sealed interface Result<T> permits Ok, Err {}
    record Ok<T>(T value) implements Result<T> {}
    record Err<T>(String reason) implements Result<T> {}

    // ── 연산: 데이터와 분리된 함수들 ───────────────────────────────
    static Result<Order> pay(Order o, Instant now) {
        return switch (o.state()) {
            case Pending _                    -> new Ok<>(o.withState(new Paid(now)));
            case Paid _, Shipped _            -> new Err<>("이미 결제됨");
            case Cancelled _                  -> new Err<>("취소된 주문");
        };
    }
    static Result<Order> ship(Order o, String trackingNo) {
        return switch (o.state()) {
            case Paid(var paidAt)             -> new Ok<>(o.withState(new Shipped(paidAt, trackingNo)));
            case Pending _                    -> new Err<>("결제 전에는 배송 불가");
            case Shipped _                    -> new Err<>("이미 배송됨");
            case Cancelled _                  -> new Err<>("취소된 주문은 배송 불가");
        };
    }
    static Result<Order> cancel(Order o, String reason) {
        return switch (o.state()) {
            case Pending _                    -> new Ok<>(o.withState(new Cancelled(reason, new NoRefund())));
            case Paid(var paidAt)             -> new Ok<>(o.withState(new Cancelled(reason, new RefundDue(paidAt))));
            case Shipped _                    -> new Err<>("배송 후에는 반품 절차로");
            case Cancelled _                  -> new Err<>("이미 취소됨");
        };
    }
    static long refundAmount(Order o) {                       // 새 "연산" 추가 = 함수 하나 추가
        return switch (o.state()) {
            case Cancelled(_, RefundDue _)                         -> o.amount();
            case Cancelled(_, NoRefund _), Pending _, Paid _, Shipped _ -> 0;   // 중첩 패턴까지 완전
        };
    }
    static String label(OrderState s) {
        return switch (s) {
            case Pending _                  -> "결제 대기";
            case Paid(var at)               -> "결제 완료 (" + at + ")";
            case Shipped(_, var trk)        -> "배송 중 [" + trk + "]";
            case Cancelled(var r, RefundDue _) -> "취소: " + r + " (환불 대상)";
            case Cancelled(var r, NoRefund _)  -> "취소: " + r;
        };
    }

    static Order unwrap(Result<Order> r) {
        return switch (r) {
            case Ok<Order>(var v) -> v;
            case Err<Order>(var why) -> { System.out.println("    ✗ " + why); yield null; }
        };
    }

    public static void main(String[] args) {
        Instant t = Instant.parse("2026-10-22T09:00:00Z");
        Order o = new Order(1, 30_000, new Pending());
        System.out.println("1) " + label(o.state()));
        System.out.println("2) 결제 전 배송 시도"); unwrap(ship(o, "TRK-1"));
        o = unwrap(pay(o, t));                 System.out.println("3) " + label(o.state()));
        Order paid = o;
        o = unwrap(ship(o, "TRK-1"));          System.out.println("4) " + label(o.state()));
        System.out.println("5) 배송 후 취소 시도"); unwrap(cancel(o, "변심"));
        Order c = unwrap(cancel(paid, "재고 없음"));
        System.out.println("6) " + label(c.state()) + ", 환불 " + refundAmount(c) + "원");

        try { new Shipped(t, " "); } catch (IllegalArgumentException e) { System.out.println("7) 빈 송장 → " + e.getMessage()); }
        // new Cancelled(...)에 trackingNo를 넣을 자리는 아예 없어요: "취소+송장" 상태는 만들 수 없음
    }
}

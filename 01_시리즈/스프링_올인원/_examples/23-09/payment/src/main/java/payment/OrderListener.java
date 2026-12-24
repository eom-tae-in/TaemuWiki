package payment;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** 주문 소식을 듣고 "무엇을 바라는지"만 적어요. 카드사는 여기서 부르지 않아요. */
@Component
class OrderListener {
    private final PaymentStore payments;

    OrderListener(PaymentStore payments) {
        this.payments = payments;
    }

    @KafkaListener(topics = "orders", groupId = "payment")
    void on(OrderEvent event) {
        switch (event.type()) {
            case PLACED -> payments.wantPaid(event.orderId(), event.memberId(), event.finalPrice());
            case CANCELED -> payments.wantCanceled(event.orderId(), event.memberId(), event.finalPrice());
            case PAID -> { }                                              // 우리가 알려 준 소식이에요
        }
    }

    record OrderEvent(Type type, long orderId, long memberId, int finalPrice) {
        enum Type { PLACED, PAID, CANCELED }
    }
}

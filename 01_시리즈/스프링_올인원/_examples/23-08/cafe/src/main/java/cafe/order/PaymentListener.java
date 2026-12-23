package cafe.order;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** 결제 서비스가 보낸 답을 들어요. */
@Component
public class PaymentListener {
    private final OrderService orders;

    public PaymentListener(OrderService orders) {
        this.orders = orders;
    }

    @KafkaListener(topics = "payments", groupId = "order")
    public void on(PaymentResult result) {
        switch (result.type()) {
            case APPROVED -> orders.paid(result.orderId());
            case DECLINED -> orders.unpaid(result.orderId(), result.reason());
            case CANCELED -> { }                                          // 돈을 돌려준 소식. 주문은 이미 취소돼 있어요
        }
    }

    /** 우리에게 필요한 칸만 적어요. 결제 쪽이 칸을 더해도 여기는 안 바뀌어요. */
    record PaymentResult(Type type, Long orderId, String reason) {
        enum Type { APPROVED, DECLINED, CANCELED }
    }
}

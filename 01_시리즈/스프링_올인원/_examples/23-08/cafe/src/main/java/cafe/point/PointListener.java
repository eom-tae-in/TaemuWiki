package cafe.point;

import cafe.order.OrderEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PointListener {
    private final PointService points;

    public PointListener(PointService points) {
        this.points = points;
    }

    @KafkaListener(topics = OrderEvent.TOPIC, groupId = "point")
    public void on(OrderEvent event) {
        switch (event.type()) {
            case PLACED -> { }                                            // 아직 돈을 안 받았어요
            case PAID -> points.earn(event.orderId(), event.memberId(), event.finalPrice());
            case CANCELED -> points.cancel(event.orderId());
        }
    }
}

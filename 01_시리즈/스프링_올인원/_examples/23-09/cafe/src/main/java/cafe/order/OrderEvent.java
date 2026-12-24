package cafe.order;

import cafe.common.ExternalEvent;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.UUID;

/** 주문에 일어난 일. 이름이나 연락처는 넣지 않아요. */
public record OrderEvent(UUID eventId, Type type, Long orderId, Long memberId, String summary, int finalPrice, String reason,
                         Instant occurredAt) implements ExternalEvent {
    public static final String TOPIC = "orders";

    public enum Type { PLACED, PAID, CANCELED }

    static OrderEvent of(Type type, Order order, Instant now) {
        return new OrderEvent(UUID.randomUUID(), type, order.id(), order.member().id(), order.summary(), order.finalPrice(), order.cancelReason(), now);
    }

    @Override
    @JsonIgnore
    public String topic() { return TOPIC; }

    @Override
    @JsonIgnore
    public String key() { return orderId.toString(); }
}

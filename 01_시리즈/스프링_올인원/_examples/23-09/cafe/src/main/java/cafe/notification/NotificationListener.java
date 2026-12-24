package cafe.notification;

import cafe.order.OrderEvent;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NotificationListener {
    private final JdbcClient jdbc;
    private final Notifier notifier;

    public NotificationListener(JdbcClient jdbc, Notifier notifier) {
        this.jdbc = jdbc;
        this.notifier = notifier;
    }

    @KafkaListener(topics = OrderEvent.TOPIC, groupId = "notification")
    @Transactional
    public void on(OrderEvent event) {
        if (event.type() == OrderEvent.Type.PLACED) {
            return;                                                       // 결제가 끝나면 알려요
        }
        String message = "%d번 주문(%s)을 %s".formatted(event.orderId(), event.summary(), switch (event.type()) {
            case PLACED, PAID -> "만들기 시작했어요";
            case CANCELED -> "취소했어요. " + event.reason();
        });
        int first = jdbc.sql("insert into notification (event_id, member_id, message) values (?, ?, ?) on conflict do nothing")
                .params(event.eventId(), event.memberId(), message).update();
        if (first == 1) {
            notifier.send(event.eventId(), event.memberId(), message);    // 실패하면 위의 기록도 되돌려지고, 다시 와요
        }
    }
}

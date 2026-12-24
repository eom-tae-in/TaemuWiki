package cafe.order;

import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 결제의 답을 끝없이 기다리지 않아요. 그동안 재고가 묶여 있으니까요. */
@Component
public class UnpaidOrders {
    private static final Logger log = LoggerFactory.getLogger(UnpaidOrders.class);
    private final OrderRepository orderRepository;
    private final OrderService orders;
    private final Clock clock;
    private final Duration patience;

    public UnpaidOrders(OrderRepository orderRepository, OrderService orders, Clock clock,
                        @Value("${cafe.order.payment-patience}") Duration patience) {
        this.orderRepository = orderRepository;
        this.orders = orders;
        this.clock = clock;
        this.patience = patience;
    }

    @Scheduled(fixedDelayString = "${cafe.order.unpaid-check}")
    public void giveUp() {
        for (Long id : orderRepository.findUnpaidBefore(clock.instant().minus(patience))) {
            try {
                orders.unpaid(id, "결제가 끝나지 않았어요");
            } catch (ConcurrencyFailureException e) {
                log.debug("{}번 주문은 방금 다른 곳에서 바뀌었어요", id);      // 결제가 막 끝났거나, 다른 서버가 먼저 봤어요
            }
        }
    }
}

package cafe.monitoring;

import cafe.order.OrderEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** CPU가 아니라 카페가 잘 돌아가는지를 재요. */
@Component
public class BusinessMetrics {
    private final Map<OrderEvent.Type, Counter> orders = new EnumMap<>(OrderEvent.Type.class);
    private final Map<OrderEvent.Type, Counter> sales = new EnumMap<>(OrderEvent.Type.class);

    public BusinessMetrics(MeterRegistry registry, JdbcClient jdbc) {
        for (OrderEvent.Type type : OrderEvent.Type.values()) {           // 미리 만들어 0부터 보여요
            orders.put(type, Counter.builder("cafe.orders").tag("type", type.name()).register(registry));
            sales.put(type, Counter.builder("cafe.sales").tag("type", type.name()).baseUnit("won").register(registry));
        }
        Gauge.builder("cafe.outbox.lag", () -> number(jdbc, """
                        select coalesce(extract(epoch from now() - min(created_at)), 0) from outbox where sent_at is null"""))
                .baseUnit("seconds").description("가장 오래 기다린 편지의 나이").register(registry);
        Gauge.builder("cafe.settlement.age", () -> number(jdbc, """
                        select coalesce((now() at time zone 'Asia/Seoul')::date - max(sales_date), 0) from daily_settlement"""))
                .baseUnit("days").description("마지막으로 정산한 날에서 며칠 지났나. 1이면 어제까지 끝난 거예요").register(registry);
    }

    @TransactionalEventListener                                           // 커밋된 주문만 세요
    public void count(OrderEvent event) {
        orders.get(event.type()).increment();
        sales.get(event.type()).increment(event.finalPrice());
    }

    private static double number(JdbcClient jdbc, String sql) {
        return jdbc.sql(sql).query(Double.class).single();
    }
}

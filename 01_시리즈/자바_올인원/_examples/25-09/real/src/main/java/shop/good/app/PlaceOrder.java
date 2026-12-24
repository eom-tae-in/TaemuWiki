package shop.good.app;

import java.time.Clock;
import shop.good.domain.Order;
import shop.good.domain.OrderRepository;

public class PlaceOrder {
    private final OrderRepository orders;
    private final Clock clock;
    public PlaceOrder(OrderRepository orders, Clock clock) { this.orders = orders; this.clock = clock; }
    public Order place(String id, long amount) { Order o = new Order(id, amount, clock.instant()); orders.save(o); return o; }
}

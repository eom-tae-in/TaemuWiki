package shop.bad.app;

import shop.bad.domain.Order;
import shop.bad.web.OrderController;

public class PlaceOrder {
    public Order place() { OrderController.log("주문"); return new Order(); }     // ✗ 응용 → 웹
}

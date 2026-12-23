package shop.good.web;

import shop.good.app.PlaceOrder;

public class OrderController {
    private final PlaceOrder placeOrder;
    public OrderController(PlaceOrder placeOrder) { this.placeOrder = placeOrder; }
    public String post(String id, long amount) { return placeOrder.place(id, amount).id(); }
}

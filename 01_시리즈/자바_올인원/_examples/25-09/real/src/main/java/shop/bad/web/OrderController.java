package shop.bad.web;

import shop.bad.app.PlaceOrder;

public class OrderController {
    static final PlaceOrder USE_CASE = new PlaceOrder();
    public static void log(String s) { System.out.println(s); }
    public String post() { return USE_CASE.place().toString(); }
}

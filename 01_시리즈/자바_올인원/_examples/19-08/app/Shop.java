package app;

public class Shop {
    int orders;
    public String order(String item, int qty) {
        orders++;
        return item + " × " + qty + " = " + price(item) * qty + "원";
    }
    int price(String item) {
        try { Thread.sleep(5); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return item.length() * 6_000;
    }
}

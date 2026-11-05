package shop;

import mini.Annotations.Component;
import mini.Annotations.Value;

@Component
public class PriceConfig {
    private final int unitPrice;
    private final int discountPercent;

    public PriceConfig(@Value("${shop.unit-price:1000}") int unitPrice, @Value("${shop.discount-percent:0}") int discountPercent) {
        this.unitPrice = unitPrice;
        this.discountPercent = discountPercent;
    }

    public int total(int qty) { return unitPrice * qty * (100 - discountPercent) / 100; }
    @Override public String toString() { return "단가 " + unitPrice + ", 할인 " + discountPercent + "%"; }
}

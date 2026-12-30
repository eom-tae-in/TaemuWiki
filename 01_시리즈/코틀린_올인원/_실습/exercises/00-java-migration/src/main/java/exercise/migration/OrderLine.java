package exercise.migration;

import java.util.Objects;

/** 주문 한 줄. memo는 없으면 null이에요. */
public final class OrderLine {
    private final String menu;
    private final int price;
    private final int count;
    private final String memo;

    public OrderLine(String menu, int price) {
        this(menu, price, 1);
    }

    public OrderLine(String menu, int price, int count) {
        this(menu, price, count, null);
    }

    public OrderLine(String menu, int price, int count, String memo) {
        if (count < 1) {
            throw new IllegalArgumentException("한 개부터 담아요: " + count);
        }
        this.menu = menu;
        this.price = price;
        this.count = count;
        this.memo = memo;
    }

    public String getMenu() {
        return menu;
    }

    public int getPrice() {
        return price;
    }

    public int getCount() {
        return count;
    }

    public String getMemo() {
        return memo;
    }

    public int getTotal() {
        return price * count;
    }

    public OrderLine withCount(int count) {
        return new OrderLine(menu, price, count, memo);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof OrderLine line
            && menu.equals(line.menu)
            && price == line.price
            && count == line.count
            && Objects.equals(memo, line.memo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(menu, price, count, memo);
    }
}

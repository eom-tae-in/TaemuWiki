package cafe.order;

public record Order(Long id, String memberName, String menuName, int price, int discount) {

    public int finalPrice() {
        return price - discount;
    }

    Order withId(Long id) {
        return new Order(id, memberName, menuName, price, discount);
    }
}

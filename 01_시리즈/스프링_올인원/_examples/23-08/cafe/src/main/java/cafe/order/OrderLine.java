package cafe.order;

import cafe.menu.MenuView;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class OrderLine {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;
    private Long menuId;
    private String menuName;
    private int unitPrice;
    private int quantity;

    protected OrderLine() {
    }

    public OrderLine(MenuView menu, int quantity) {
        this.menuId = menu.id();
        this.menuName = menu.name();
        this.unitPrice = menu.price();      // 주문한 순간의 가격. 나중에 메뉴 값이 올라도 안 바뀌어요
        this.quantity = quantity;
    }

    void belongTo(Order order) { this.order = order; }

    public Long menuId() { return menuId; }

    public String menuName() { return menuName; }

    public int unitPrice() { return unitPrice; }

    public int quantity() { return quantity; }

    int amount() { return unitPrice * quantity; }
}

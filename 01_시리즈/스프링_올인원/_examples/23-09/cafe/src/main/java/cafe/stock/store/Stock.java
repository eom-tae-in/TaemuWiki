package cafe.stock.store;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Stock {
    @Id
    private Long menuId;
    private int quantity;

    protected Stock() {
    }

    public Stock(Long menuId, int quantity) {
        this.menuId = menuId;
        this.quantity = quantity;
    }

    public Long menuId() { return menuId; }

    public int quantity() { return quantity; }
}

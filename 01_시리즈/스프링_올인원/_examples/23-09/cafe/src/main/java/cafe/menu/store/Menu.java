package cafe.menu.store;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Menu {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private int price;

    protected Menu() {
    }

    public Menu(String name, int price) {
        this.name = name;
        this.price = price;
    }

    public Long id() { return id; }

    public String name() { return name; }

    public int price() { return price; }
}

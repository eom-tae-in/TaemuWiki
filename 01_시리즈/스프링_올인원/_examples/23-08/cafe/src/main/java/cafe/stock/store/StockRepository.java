package cafe.stock.store;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface StockRepository extends JpaRepository<Stock, Long> {

    @Modifying
    @Query("update Stock s set s.quantity = s.quantity - :amount where s.menuId = :menuId and s.quantity >= :amount")
    int decrease(Long menuId, int amount);

    @Modifying
    @Query("update Stock s set s.quantity = s.quantity + :amount where s.menuId = :menuId")
    int increase(Long menuId, int amount);
}

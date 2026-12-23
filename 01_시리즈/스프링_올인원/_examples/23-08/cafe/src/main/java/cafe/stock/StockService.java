package cafe.stock;

import cafe.common.ConflictException;
import cafe.stock.store.Stock;
import cafe.stock.store.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)      // 혼자서는 못 불러요. 부른 쪽의 트랜잭션 안에서만
public class StockService {
    private final StockRepository stockRepository;

    public StockService(StockRepository stockRepository) {
        this.stockRepository = stockRepository;
    }

    public void open(Long menuId, int quantity) {
        stockRepository.save(new Stock(menuId, quantity));
    }

    public void take(Long menuId, String menuName, int amount) {
        if (stockRepository.decrease(menuId, amount) == 0) {
            throw new ConflictException("재고 부족: " + menuName);
        }
    }

    public void putBack(Long menuId, int amount) {
        stockRepository.increase(menuId, amount);
    }
}

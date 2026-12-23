package cafe.menu;

import cafe.common.ConflictException;
import cafe.common.NotFoundException;
import cafe.stock.Stock;
import cafe.stock.StockRepository;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MenuService {
    private final MenuRepository menuRepository;
    private final StockRepository stockRepository;

    public MenuService(MenuRepository menuRepository, StockRepository stockRepository) {
        this.menuRepository = menuRepository;
        this.stockRepository = stockRepository;
    }

    @PreAuthorize("hasRole('OWNER')")
    @Transactional
    public MenuView register(String name, int price, int stock) {
        try {
            Menu menu = menuRepository.saveAndFlush(new Menu(name, price));      // 지금 바로 넣어 봐야 겹쳤는지 알아요
            stockRepository.save(new Stock(menu.id(), stock));
            return MenuView.from(menu);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("이미 있는 메뉴: " + name);
        }
    }

    /** 손님이 가장 많이 보는 화면. 1초만 기억해도 DB에는 서버마다 초당 한 번만 가요. 주문은 이 값을 안 써요. */
    @Cacheable(cacheNames = "menus", sync = true)
    public List<MenuView> menus() {
        return menuRepository.findAllByOrderByPrice().stream().map(MenuView::from).toList();
    }

    public MenuView menu(Long id) {
        return menuRepository.findById(id).map(MenuView::from).orElseThrow(() -> new NotFoundException("메뉴 없음: " + id));
    }
}

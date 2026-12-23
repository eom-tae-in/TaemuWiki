package cafe.menu;

import cafe.common.ConflictException;
import cafe.common.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class MenuService {
    private final MenuRepository menuRepository;

    public MenuService(MenuRepository menuRepository) {
        this.menuRepository = menuRepository;
    }

    public Menu register(Menu menu) {
        if (!menuRepository.saveIfAbsent(menu)) {
            throw new ConflictException("이미 있는 메뉴: " + menu.name());
        }
        return menu;
    }

    public List<Menu> menus() {
        return menuRepository.findAll();
    }

    public Menu menu(String name) {
        return menuRepository.findByName(name)
                .orElseThrow(() -> new NotFoundException("메뉴 없음: " + name));
    }
}

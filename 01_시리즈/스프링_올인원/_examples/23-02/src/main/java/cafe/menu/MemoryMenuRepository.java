package cafe.menu;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class MemoryMenuRepository implements MenuRepository {
    private final Map<String, Menu> store = new ConcurrentHashMap<>();

    @Override
    public boolean saveIfAbsent(Menu menu) {
        return store.putIfAbsent(menu.name(), menu) == null;      // 확인과 저장을 한 번에
    }

    @Override
    public Optional<Menu> findByName(String name) {
        return Optional.ofNullable(store.get(name));
    }

    @Override
    public List<Menu> findAll() {
        return store.values().stream().sorted(Comparator.comparing(Menu::price)).toList();
    }
}

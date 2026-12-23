package cafe.menu;

import java.util.List;
import java.util.Optional;

public interface MenuRepository {
    boolean saveIfAbsent(Menu menu);

    Optional<Menu> findByName(String name);

    List<Menu> findAll();
}

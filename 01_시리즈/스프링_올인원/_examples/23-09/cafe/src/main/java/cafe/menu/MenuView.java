package cafe.menu;

import cafe.menu.store.Menu;
/** 밖으로 나가는 메뉴의 사진. */
public record MenuView(Long id, String name, int price) {
    static MenuView from(Menu menu) {
        return new MenuView(menu.id(), menu.name(), menu.price());
    }
}

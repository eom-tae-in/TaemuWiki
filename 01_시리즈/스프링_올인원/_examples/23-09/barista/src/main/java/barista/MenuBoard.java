package barista;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 메뉴판. 이름과 가격은 카페에서, 맛과 재료는 바리스타의 수첩에서 가져와요. */
@Component
class MenuBoard {
    private static final Note UNKNOWN = new Note(null, "아직 적어 둔 게 없음", null, null);
    private final CafeApi cafe;
    private final JdbcClient jdbc;

    MenuBoard(CafeApi cafe, JdbcClient jdbc) {
        this.cafe = cafe;
        this.jdbc = jdbc;
    }

    List<Item> items() {
        Map<String, Note> notes = jdbc.sql("select menu_name, taste, caffeine_mg, allergens from menu_note").query(Note.class).list().stream()
                .collect(Collectors.toMap(Note::menuName, note -> note));
        return cafe.menus().stream().map(menu -> {
            Note note = notes.getOrDefault(menu.name(), UNKNOWN);
            return new Item(menu.id(), menu.name(), menu.price(), note.taste(), note.caffeineMg(), note.allergens());
        }).toList();
    }

    /** 글에 나온 메뉴. 긴 이름부터 찾아 지워요. "디카페인 아메리카노"를 보고 "아메리카노" 카드까지 꺼내지 않게요. */
    static List<Item> mentioned(List<Item> menus, String text) {
        List<Item> found = new ArrayList<>();
        String rest = text;
        for (Item menu : menus.stream().sorted(Comparator.comparingInt((Item m) -> m.name().length()).reversed()).toList()) {
            if (rest.contains(menu.name())) {
                found.add(menu);
                rest = rest.replace(menu.name(), "");
            }
        }
        return found;
    }

    private record Note(String menuName, String taste, Integer caffeineMg, String allergens) {
    }

    record Item(long id, String name, int price, String taste, Integer caffeineMg, String allergens) {
        /** 모델에게 보여 줄 한 줄. */
        String line() {
            return "%s | %,d원 | %s | 카페인 %s | 알레르기 재료: %s".formatted(name, price, taste,
                    caffeineMg == null ? "모름" : caffeineMg + "mg", allergens == null ? "모름(직원에게 확인)" : allergens.isEmpty() ? "없음" : allergens);
        }
    }
}

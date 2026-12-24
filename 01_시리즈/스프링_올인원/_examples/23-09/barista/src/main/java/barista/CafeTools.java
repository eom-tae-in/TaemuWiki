package barista;

import barista.CafeApi.Order;
import barista.MenuBoard.Item;
import barista.Reviews.Found;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/** 모델이 부탁할 수 있는 일의 전부예요. 손님 한 명의 질문 하나마다 새로 만들고, 그 손님의 출입증을 쥐고 있어요. */
class CafeTools {
    private final String token;
    private final List<Item> menus;
    private final CafeApi cafe;
    private final Reviews reviews;
    private final Notepad notepad;

    CafeTools(String token, List<Item> menus, CafeApi cafe, Reviews reviews, Notepad notepad) {
        this.token = token;
        this.menus = menus;
        this.cafe = cafe;
        this.reviews = reviews;
        this.notepad = notepad;
    }

    @Tool(description = "다른 손님들이 쓴 후기에서 맛, 양, 분위기에 대한 이야기를 찾는다.")
    List<Found> reviews(@ToolParam(description = "찾을 내용을 온전한 한 문장으로. 예: 카페모카는 많이 단가요") String query) {
        List<Found> found = reviews.search(query, 5);
        notepad.sources(found);
        return found;
    }

    @Tool(description = "지금 이야기하는 손님의 최근 주문 다섯 개와 진행 상태를 가져온다.")
    List<String> myOrders() {
        List<Order> orders = cafe.recentOrders(token, 5);
        notepad.orders(orders);
        return orders.stream().map(CafeTools::describe).toList();
    }

    @Tool(description = "손님이 주문하고 싶어 하면 주문서를 적는다. 주문이 되는 것은 아니고, 손님이 화면에서 확인 버튼을 눌러야 주문된다.")
    String prepareOrder(@ToolParam(description = "메뉴판에 적힌 이름과 잔 수") List<Wish> wishes) {
        List<Draft.Line> lines = wishes.stream().map(wish -> menus.stream().filter(menu -> menu.name().equals(wish.menu())).findFirst()
                .map(menu -> new Draft.Line(menu.id(), menu.name(), menu.price(), wish.quantity(), menu.allergens()))
                .orElseThrow(() -> new IllegalArgumentException(wish.menu() + "은(는) 없는 메뉴예요. 있는 메뉴: "
                        + menus.stream().map(Item::name).collect(Collectors.joining(", "))))).toList();
        if (lines.isEmpty() || lines.stream().anyMatch(line -> line.quantity() < 1 || line.quantity() > 20)) {
            throw new IllegalArgumentException("메뉴마다 1잔에서 20잔까지 적을 수 있어요");
        }
        Draft draft = new Draft(lines, lines.stream().mapToInt(line -> line.price() * line.quantity()).sum());
        notepad.draft(draft);
        return "주문서를 화면에 보여 줬어요. 합계 %,d원. 손님이 확인 버튼을 눌러야 주문돼요".formatted(draft.total());
    }

    private static String describe(Order order) {
        String lines = order.lines().stream().map(line -> line.menuName() + " " + line.quantity() + "잔").collect(Collectors.joining(", "));
        String status = switch (order.status()) {
            case "ORDERED" -> "결제 확인 중";
            case "PAID" -> "결제 완료, 만드는 중";
            case "COMPLETED" -> "완료";
            case "CANCELED" -> "취소됨(" + order.cancelReason() + ")";
            default -> order.status();
        };
        return "%d번 %s, %,d원, %s, %s 주문".formatted(order.id(), lines, order.finalPrice(), status, order.orderedAt());
    }

    record Wish(String menu, int quantity) {
    }

    /** 화면이 확인 버튼과 함께 보여 줄 주문서. 가격과 알레르기 재료는 모델의 말이 아니라 메뉴판에서 와요. */
    record Draft(List<Line> lines, int total) {
        record Line(long menuId, String menu, int price, int quantity, String allergens) {
        }
    }

    /** 도구가 일하며 남긴 것. 모델의 글과 따로 화면에 보내요. */
    interface Notepad {
        void sources(List<Found> found);

        void orders(List<Order> orders);

        void draft(Draft draft);
    }
}

package barista;

import barista.MenuBoard.Item;
import barista.Reviews.Found;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** 다른 AI 앱에 빌려주는 도구. 누구나 봐도 되는 것만, 읽기만 돼요. 주문은 없어요. */
@Component
class McpTools {
    private final MenuBoard board;
    private final Reviews reviews;

    McpTools(MenuBoard board, Reviews reviews) {
        this.board = board;
        this.reviews = reviews;
    }

    @McpTool(name = "cafe_menus", description = "Spring Café가 지금 파는 메뉴와 가격, 맛, 카페인, 알레르기 재료를 모두 보여 준다",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    List<Item> menus() {
        return board.items();
    }

    @McpTool(name = "cafe_reviews", description = "Spring Café 손님들이 쓴 후기에서 맛, 양, 분위기에 대한 이야기를 찾는다",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    List<Found> reviews(@McpToolParam(description = "찾을 내용. 예: 많이 달지 않은 음료") String query) {
        return reviews.search(query, 5);
    }
}

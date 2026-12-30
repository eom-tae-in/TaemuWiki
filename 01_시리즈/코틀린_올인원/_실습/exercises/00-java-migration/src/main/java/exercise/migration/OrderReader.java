package exercise.migration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** "라떼*2, 모카" 같은 글을 주문으로 읽어요. 끝에 남은 쉼표는 봐줘요. */
public final class OrderReader {
    public static final int MAX_LINES = 5;

    private OrderReader() {}

    public static List<OrderLine> read(String text, Map<String, Integer> prices) throws OrderFormatException {
        if (text.isBlank()) {
            throw new OrderFormatException("주문이 비었어요");
        }
        List<OrderLine> lines = new ArrayList<>();
        for (String cell : text.split(",")) {
            lines.add(readLine(cell.trim(), prices));
        }
        return lines;
    }

    private static OrderLine readLine(String cell, Map<String, Integer> prices) throws OrderFormatException {
        int star = cell.indexOf('*');
        String menu = star < 0 ? cell : cell.substring(0, star);
        Integer price = prices.get(menu);
        if (price == null) {
            throw new OrderFormatException("없는 메뉴예요: " + menu);
        }
        return new OrderLine(menu, price, star < 0 ? 1 : readCount(cell.substring(star + 1)));
    }

    private static int readCount(String text) throws OrderFormatException {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException problem) {
            throw new OrderFormatException("개수가 이상해요: " + text);
        }
    }
}

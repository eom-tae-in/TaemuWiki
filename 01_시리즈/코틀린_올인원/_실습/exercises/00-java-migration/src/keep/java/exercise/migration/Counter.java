package exercise.migration;

import java.util.List;
import java.util.Map;

/** 고치지 않아요. 옮긴 코틀린을 부르는 자바예요. 이 파일이 그대로 컴파일돼야 해요. */
public final class Counter {
    private final MemberBook members;
    private final Map<String, Integer> prices;

    public Counter(MemberBook members, Map<String, Integer> prices) {
        this.members = members;
        this.prices = prices;
    }

    public String order(int memberId, String text) {
        try {
            List<OrderLine> lines = OrderReader.read(text, prices);
            if (lines.size() > OrderReader.MAX_LINES) {
                return "한 번에 " + OrderReader.MAX_LINES + "줄까지예요";
            }
            return Receipt.of(members, memberId, lines).text();
        } catch (OrderFormatException problem) {
            return "다시 적어 주세요. " + problem.getMessage();
        }
    }

    public OrderLine sample() {
        return new OrderLine("라떼", 5_000);
    }

    public OrderLine oneMore(OrderLine line) {
        return line.withCount(line.getCount() + 1);
    }
}

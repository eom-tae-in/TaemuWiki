package exercise.migration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 영수증. 만든 뒤에는 바뀌지 않아요. */
public final class Receipt {
    private final String owner;
    private final List<OrderLine> lines;

    private Receipt(String owner, List<OrderLine> lines) {
        this.owner = owner;
        this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
    }

    public static Receipt of(MemberBook members, int memberId, List<OrderLine> lines) {
        String name = members.findName(memberId);
        return new Receipt(name == null ? "손님" : name, lines);
    }

    public String getOwner() {
        return owner;
    }

    public List<OrderLine> getLines() {
        return lines;
    }

    public int getTotal() {
        int total = 0;
        for (OrderLine line : lines) {
            total += line.getTotal();
        }
        return total;
    }

    /** 메뉴마다 몇 잔인지. 처음 나온 순서를 지켜요. */
    public Map<String, Integer> countsByMenu() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (OrderLine line : lines) {
            counts.merge(line.getMenu(), line.getCount(), Integer::sum);
        }
        return counts;
    }

    /** 같은 주문인지. 손님과 줄이 모두 같아야 해요. */
    public boolean sameOrder(Receipt other) {
        return owner.equals(other.owner) && lines.equals(other.lines);
    }

    public String text() {
        String body = countsByMenu().entrySet().stream()
            .map(entry -> entry.getKey() + " " + entry.getValue() + "잔")
            .collect(Collectors.joining(", "));
        return owner + ": " + body + ", 합계 " + String.format("%,d", getTotal()) + "원";
    }
}

import java.util.*;

public class RewardReplay {
    record Delivery(String tenant, String event, String ride, String rule, int points) {}
    record Receipt(String tenant, String consumer, String event) {}
    record Grant(String tenant, String ride, String rule) {}

    static String accept(Delivery x, Map<Receipt, Delivery> seen,
                         Map<Grant, Integer> ledger) {
        var r = new Receipt(x.tenant(), "rewards", x.event());
        var g = new Grant(x.tenant(), x.ride(), x.rule());
        Delivery old = seen.get(r);
        if (old != null) return old.equals(x) ? "REPLAY" : "CONFLICT";
        Integer previous = ledger.get(g);
        if (previous != null && previous.intValue() != x.points()) return "CONFLICT";
        seen.put(r, x);
        if (previous != null) return "SAME_GRANT";
        ledger.put(g, x.points());
        return "APPLIED";
    }

    public static void main(String[] args) {
        var seen = new HashMap<Receipt, Delivery>();
        var ledger = new HashMap<Grant, Integer>();
        var one = new Delivery("A", "E1", "R1", "RETURN", 200);
        var events = List.of(one, one,
            new Delivery("A", "E2", "R1", "RETURN", 200),
            new Delivery("A", "E1", "R1", "RETURN", 900));
        var results = new ArrayList<String>();
        for (var x : events) results.add(accept(x, seen, ledger));
        int points = 1000 + ledger.values().stream().mapToInt(Integer::intValue).sum();
        if (!results.equals(List.of("APPLIED", "REPLAY", "SAME_GRANT", "CONFLICT"))
                || seen.size() != 2 || ledger.size() != 1 || points != 1200) {
            throw new AssertionError(results);
        }
        System.out.println(results);
        System.out.printf("receipts=%d grants=%d balance=%d%n",
                          seen.size(), ledger.size(), points);
    }
}

import java.util.*;

public class JoinCheck {
    record Key(String tenant, String rental) {}
    record Row(String tenant, String rental, String rider,
               int billed, String attempt, Integer paid) {}

    static long[] totals(List<Row> rows) {
        var bills = new HashMap<Key, Integer>();
        var riders = new HashSet<String>();
        var attempts = new HashSet<String>();
        long paid = 0;
        for (var row : rows) {
            if (!"A".equals(row.tenant())) {
                throw new IllegalArgumentException("unexpected tenant");
            }
            var key = new Key(row.tenant(), row.rental());
            Integer prior = bills.putIfAbsent(key, row.billed());
            if (prior != null && prior.intValue() != row.billed()) {
                throw new IllegalArgumentException("conflicting bill");
            }
            riders.add(row.rider());
            if ((row.attempt() == null) != (row.paid() == null)) {
                throw new IllegalArgumentException("incomplete payment");
            }
            if (row.attempt() != null) {
                if (!attempts.add(row.attempt())) {
                    throw new IllegalArgumentException("duplicate payment");
                }
                paid += row.paid();
            }
        }
        long billed = bills.values().stream().mapToLong(Integer::longValue).sum();
        return new long[] {rows.size(), bills.size(), riders.size(),
                           billed, paid, billed - paid};
    }

    public static void main(String[] args) {
        var rows = List.of(
            new Row("A", "R02", "U1", 1000, "P02", 600),
            new Row("A", "R02", "U1", 1000, "P03", 400),
            new Row("A", "R03", "U2", 1000, "P04", 1000),
            new Row("A", "R04", "U1",  500, "P05", 200),
            new Row("A", "R05", "U3",    0, null, null)
        );
        long[] actual = totals(rows);
        long[] expected = {5, 4, 3, 2500, 2200, 300};
        if (!Arrays.equals(actual, expected)) {
            throw new AssertionError(Arrays.toString(actual));
        }
        System.out.println(Arrays.toString(actual));
    }
}

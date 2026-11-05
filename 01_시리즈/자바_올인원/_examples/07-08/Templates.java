import java.util.List;

/** 실무 쓰임새: SQL·JSON 틀 + formatted */
public class Templates {
    record Order(long id, String customer, int amount) {}

    static final String SQL = """
            SELECT o.id, o.customer, o.amount
              FROM orders o
             WHERE o.status = ?
               AND o.created_at >= ?
             ORDER BY o.id
            """;

    static final String JSON = """
            {
              "id": %d,
              "customer": "%s",
              "amount": %d
            }""";

    public static void main(String[] args) {
        System.out.print(SQL);
        for (Order o : List.of(new Order(1, "태인", 12000), new Order(2, "민지", 3500))) {
            System.out.println(JSON.formatted(o.id(), o.customer(), o.amount()));
        }
    }
}

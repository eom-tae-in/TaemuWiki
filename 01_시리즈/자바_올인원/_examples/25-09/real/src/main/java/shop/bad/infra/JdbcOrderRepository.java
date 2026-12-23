package shop.bad.infra;

import java.sql.Timestamp;
import shop.bad.domain.Order;

public class JdbcOrderRepository {
    public Timestamp now() { return new Timestamp(System.currentTimeMillis()); }
    public void save(Order o) { System.out.println("INSERT " + o.createdAt()); }
}

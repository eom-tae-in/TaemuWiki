package shop.good.infra;

import java.sql.Timestamp;
import shop.good.domain.Order;
import shop.good.domain.OrderRepository;

public class JdbcOrderRepository implements OrderRepository {
    @Override public void save(Order o) { System.out.println("INSERT " + o.id() + " " + Timestamp.from(o.createdAt())); }
}

package shop.bad.domain;

import java.sql.Timestamp;
import shop.bad.infra.JdbcOrderRepository;
import shop.bad.infra.Tables;

public class Order {
    private final Timestamp createdAt = new JdbcOrderRepository().now();        // ✗ 도메인 → 인프라, JDBC 타입
    String table() { return Tables.ORDERS; }                                     // ✗ 이것도 도메인 → 인프라지만…
    Object lazy() throws Exception { return Class.forName("shop.bad.infra.JdbcOrderRepository").getConstructor().newInstance(); }   // ✗ 이것도
    public Timestamp createdAt() { return createdAt; }
}

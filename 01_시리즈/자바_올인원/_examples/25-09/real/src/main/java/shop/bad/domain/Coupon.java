package shop.bad.domain;

import shop.bad.infra.JdbcOrderRepository;

public class Coupon {
    java.util.Date expires() { return new JdbcOrderRepository().now(); }          // ⑧의 '새 위반'
}

package shop.good.domain;

public interface OrderRepository {                       // 포트: 도메인이 정한 필요
    void save(Order order);
}

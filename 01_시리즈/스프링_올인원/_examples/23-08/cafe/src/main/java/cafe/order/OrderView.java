package cafe.order;

import java.time.Instant;
import java.util.List;

/** 트랜잭션 안에서 만들어 밖으로 내보내는 주문의 사진. 엔티티는 밖으로 나가지 않아요. */
public record OrderView(Long id, String memberName, OrderStatus status, List<LineView> lines,
                        int price, int discount, int finalPrice, String cancelReason, Instant orderedAt) {

    public record LineView(Long menuId, String menuName, int unitPrice, int quantity) {
    }

    static OrderView from(Order order) {
        return new OrderView(order.id(), order.member().name(), order.status(),
                order.lines().stream()
                        .map(l -> new LineView(l.menuId(), l.menuName(), l.unitPrice(), l.quantity())).toList(),
                order.price(), order.discount(), order.finalPrice(), order.cancelReason(), order.orderedAt());
    }
}

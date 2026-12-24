package cafe.order;

import cafe.common.ConflictException;
import cafe.discount.DiscountPolicy;
import cafe.member.Member;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    private List<OrderLine> lines = new ArrayList<>();
    @Enumerated(EnumType.STRING)
    private OrderStatus status;
    private int discount;
    private Instant orderedAt;
    private String cancelReason;
    @Version
    private long version;

    protected Order() {
    }

    public static Order place(Member member, List<OrderLine> lines, DiscountPolicy policy, Instant now) {
        Order order = new Order();
        order.member = member;
        order.status = OrderStatus.ORDERED;
        order.orderedAt = now;
        for (OrderLine line : lines) {
            line.belongTo(order);
            order.lines.add(line);
        }
        order.discount = policy.discount(member, order.price());
        return order;
    }

    /** 결제 결과는 두 번 올 수도, 취소한 뒤에 올 수도 있어요. 기다리던 주문일 때만 바뀌어요. */
    boolean pay() {
        if (status != OrderStatus.ORDERED) {
            return false;
        }
        status = OrderStatus.PAID;
        return true;
    }

    public void cancel(String reason) {
        if (status != OrderStatus.ORDERED && status != OrderStatus.PAID) {
            throw new ConflictException("취소할 수 없는 상태: " + status);
        }
        status = OrderStatus.CANCELED;
        cancelReason = reason;
    }

    public Long id() { return id; }

    public Member member() { return member; }

    public List<OrderLine> lines() { return List.copyOf(lines); }

    public OrderStatus status() { return status; }

    public int price() { return lines.stream().mapToInt(OrderLine::amount).sum(); }

    public int discount() { return discount; }

    public int finalPrice() { return price() - discount; }

    public Instant orderedAt() { return orderedAt; }

    public String cancelReason() { return cancelReason; }

    /** 아메리카노 외 1개 */
    public String summary() {
        String first = lines.getFirst().menuName();
        return lines.size() == 1 ? first : first + " 외 " + (lines.size() - 1) + "개";
    }
}

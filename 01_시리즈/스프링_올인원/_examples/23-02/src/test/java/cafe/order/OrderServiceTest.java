package cafe.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cafe.discount.DiscountPolicy;
import cafe.member.Grade;
import cafe.member.Member;
import cafe.member.MemoryMemberRepository;
import cafe.menu.Menu;
import cafe.menu.MemoryMenuRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderServiceTest {
    private final MemoryMemberRepository members = new MemoryMemberRepository();
    private final MemoryMenuRepository menus = new MemoryMenuRepository();

    @BeforeEach
    void setUp() {
        members.save(new Member("태인", Grade.VIP));
        menus.saveIfAbsent(new Menu("아메리카노", 4_500));
    }

    private OrderService orderService(DiscountPolicy policy) {
        return new OrderService(members, menus, new MemoryOrderRepository(), policy);
    }

    @Test
    void 할인_정책이_계산한_금액만큼_깎는다() {
        Order order = orderService((member, price) -> price / 2).createOrder("태인", "아메리카노");

        assertThat(order.id()).isEqualTo(1L);
        assertThat(order.discount()).isEqualTo(2_250);
        assertThat(order.finalPrice()).isEqualTo(2_250);
    }

    @Test
    void 없는_회원이면_주문할_수_없다() {
        assertThatThrownBy(() -> orderService((member, price) -> 0).createOrder("유령", "아메리카노"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("회원 없음: 유령");
    }
}

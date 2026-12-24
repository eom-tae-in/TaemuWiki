package cafe.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cafe.common.ConflictException;
import cafe.member.Grade;
import cafe.member.Member;
import cafe.menu.MenuView;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderTest {
    private final Member vip = new Member("태인", Grade.VIP);
    private final MenuView americano = new MenuView(1L, "아메리카노", 4_500);
    private final MenuView latte = new MenuView(2L, "카페라떼", 5_000);

    private Order order() {
        return Order.place(vip, List.of(new OrderLine(americano, 2), new OrderLine(latte, 1)),
                (member, price) -> price / 2, Instant.EPOCH);
    }

    @Test
    void 항목을_모두_더한_금액에_할인_정책을_쓴다() {
        assertThat(order().price()).isEqualTo(14_000);
        assertThat(order().finalPrice()).isEqualTo(7_000);
    }

    @Test
    void 이미_취소한_주문은_또_취소할_수_없다() {
        Order order = order();
        order.cancel("손님이 취소했어요");

        assertThatThrownBy(() -> order.cancel("또")).isInstanceOf(ConflictException.class).hasMessage("취소할 수 없는 상태: CANCELED");
    }

    @Test
    void 결제_소식은_기다리던_주문만_바꾼다() {
        Order order = order();
        assertThat(order.pay()).isTrue();
        assertThat(order.pay()).isFalse();                                // 같은 소식이 또 왔어요

        Order late = order();
        late.cancel("결제가 끝나지 않았어요");
        assertThat(late.pay()).isFalse();                                 // 취소한 뒤에 왔어요
        assertThat(late.status()).isEqualTo(OrderStatus.CANCELED);
    }
}

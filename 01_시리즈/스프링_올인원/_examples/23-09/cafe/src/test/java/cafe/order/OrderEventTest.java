package cafe.order;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import cafe.member.Grade;
import cafe.member.Member;
import cafe.menu.MenuView;
import cafe.point.PointService;
import cafe.support.FakeNotifier;
import cafe.support.FakePayments;
import cafe.support.IntegrationTest;
import cafe.support.TestData;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class OrderEventTest {
    @Autowired OrderService orders;
    @Autowired PointService points;
    @Autowired FakeNotifier notifier;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate transaction;
    @Autowired ConsumerFactory<String, String> consumers;
    @Autowired FakePayments payments;
    @Autowired UnpaidOrders unpaid;

    @Test
    void 결제되면_포인트와_알림이_오고_취소하면_되돌아간다() {
        Member member = data.member(Grade.VIP);
        MenuView menu = data.menu(4_500, 10);

        OrderView order = orders.createOrder(member.id(), List.of(new OrderService.Item(menu.id(), 2)));
        payments.answers("APPROVED", order.id(), null);
        await().atMost(10, SECONDS).untilAsserted(() -> {
            assertThat(points.balance(member.id())).isEqualTo(80);        // 8,000원의 1%
            assertThat(notifier.messagesTo(member.id())).containsExactly(order.id() + "번 주문(" + menu.name() + ")을 만들기 시작했어요");
        });

        orders.cancel(member.id(), order.id());
        await().atMost(10, SECONDS).untilAsserted(() -> assertThat(points.balance(member.id())).isZero());
    }

    @Test
    void 같은_편지가_두_번_와도_한_번만_쌓는다() {
        Member member = data.member(Grade.BASIC);
        OrderView order = orders.createOrder(member.id(), List.of(new OrderService.Item(data.menu(5_000, 10).id(), 1)));
        orders.paid(order.id());
        await().atMost(10, SECONDS).until(() -> points.balance(member.id()) == 50);

        jdbc.sql("update outbox set sent_at = null where msg_key = ?").param(order.id().toString()).update();   // 표시하기 전에 죽었다면
        await().atMost(10, SECONDS).until(() -> waiting(order.id()) == 0);
        OrderView next = orders.createOrder(member.id(), List.of(new OrderService.Item(data.menu(7_000, 10).id(), 1)));
        orders.paid(next.id());

        await().atMost(10, SECONDS).untilAsserted(() -> assertThat(notifier.messagesTo(member.id()))
                .anyMatch(m -> m.startsWith(next.id().toString())));
        await().pollDelay(Duration.ofMillis(500)).untilAsserted(() -> {
            assertThat(points.balance(member.id())).isEqualTo(120);
            assertThat(notifier.messagesTo(member.id())).hasSize(2);
        });
    }

    @Test
    void 결제가_거절되면_취소하고_재고를_돌려놓는다() {
        Member member = data.member(Grade.BASIC);
        MenuView menu = data.menu(4_500, 10);
        OrderView order = orders.createOrder(member.id(), List.of(new OrderService.Item(menu.id(), 3)));
        assertThat(data.stockOf(menu)).isEqualTo(7);

        payments.answers("DECLINED", order.id(), "한도 초과");
        payments.answers("DECLINED", order.id(), "한도 초과");              // 두 번 와도

        await().atMost(10, SECONDS).untilAsserted(() -> assertThat(notifier.messagesTo(member.id()))
                .containsExactly(order.id() + "번 주문(" + menu.name() + ")을 취소했어요. 한도 초과"));
        assertThat(data.stockOf(menu)).isEqualTo(10);
        assertThat(points.balance(member.id())).isZero();
    }

    @Test
    void 결제가_끝나지_않으면_기다리다_취소한다() {
        Member member = data.member(Grade.BASIC);
        MenuView menu = data.menu(4_500, 10);
        OrderView forgotten = orders.createOrder(member.id(), List.of(new OrderService.Item(menu.id(), 1)));
        OrderView fresh = orders.createOrder(member.id(), List.of(new OrderService.Item(menu.id(), 1)));
        jdbc.sql("update orders set ordered_at = ordered_at - interval '6 minutes' where id = ?").param(forgotten.id()).update();

        unpaid.giveUp();

        assertThat(orders.order(member.id(), forgotten.id()).status()).isEqualTo(OrderStatus.CANCELED);
        assertThat(orders.order(member.id(), fresh.id()).status()).isEqualTo(OrderStatus.ORDERED);
        assertThat(data.stockOf(menu)).isEqualTo(9);
    }

    @Test
    void 되돌려진_주문은_편지도_남기지_않는다() {
        Member member = data.member(Grade.BASIC);
        MenuView menu = data.menu(4_500, 10);

        transaction.executeWithoutResult(status -> {
            orders.createOrder(member.id(), List.of(new OrderService.Item(menu.id(), 1)));
            assertThat(letters(member)).isOne();                         // 적기는 했는데
            status.setRollbackOnly();
        });

        assertThat(letters(member)).isZero();                            // 주문과 함께 사라졌어요
    }

    @Test
    void 알림이_고장_나도_포인트는_쌓이고_편지는_따로_모인다() {
        Member unlucky = data.member(Grade.BASIC);
        Member next = data.member(Grade.BASIC);
        notifier.breakFor(unlucky.id());
        MenuView menu = data.menu(5_000, 10);

        try (var dead = consumers.createConsumer("test-dead-" + unlucky.id(), "")) {
            dead.subscribe(List.of("orders-dlt"));
            OrderView lost = orders.createOrder(unlucky.id(), List.of(new OrderService.Item(menu.id(), 1)));
            orders.paid(lost.id());
            orders.paid(orders.createOrder(next.id(), List.of(new OrderService.Item(menu.id(), 1))).id());

            await().atMost(20, SECONDS).untilAsserted(() -> {
                assertThat(dead.poll(Duration.ofMillis(200))).anyMatch(r -> r.key().equals(lost.id().toString()));
            });
        }
        assertThat(points.balance(unlucky.id())).isEqualTo(50);
        assertThat(notifier.messagesTo(unlucky.id())).hasSize(4);         // 처음 한 번 + 다시 세 번
        await().atMost(10, SECONDS).until(() -> notifier.messagesTo(next.id()).size() == 1);
    }

    private long letters(Member member) {
        return jdbc.sql("select count(*) from outbox where payload like ?").param("%\"memberId\":" + member.id() + ",%")
                .query(Long.class).single();
    }

    private long waiting(Long orderId) {
        return jdbc.sql("select count(*) from outbox where msg_key = ? and sent_at is null").param(orderId.toString())
                .query(Long.class).single();
    }
}

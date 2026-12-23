package cafe.order;

import static org.assertj.core.api.Assertions.assertThat;

import cafe.member.Grade;
import cafe.member.Member;
import cafe.menu.MenuView;
import cafe.support.IntegrationTest;
import cafe.support.TestData;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

@IntegrationTest
class OrderFlowTest {
    @Autowired RestTestClient client;
    @Autowired TestData data;

    @Test
    void 주문하고_조회하고_취소한다() {
        Member vip = data.member(Grade.VIP);
        MenuView americano = data.menu(4_500, 10);
        MenuView latte = data.menu(5_000, 10);

        OrderView created = as(vip).post().uri("/api/orders").contentType(MediaType.APPLICATION_JSON)
                .body(order(line(latte, 1), line(americano, 2)))
                .exchange().expectStatus().isCreated().expectBody(OrderView.class).returnResult().getResponseBody();
        assertThat(created.finalPrice()).isEqualTo(13_000);
        assertThat(data.stockOf(americano)).isEqualTo(8);

        as(vip).get().uri("/api/orders/{id}", created.id())
                .exchange().expectStatus().isOk().expectBody(OrderView.class).isEqualTo(created);

        as(vip).post().uri("/api/orders/{id}/cancel", created.id()).exchange().expectStatus().isOk();
        assertThat(data.stockOf(americano)).isEqualTo(10);
    }

    @Test
    void 하나라도_모자라면_재고를_모두_되돌린다() {
        Member member = data.member(Grade.BASIC);
        MenuView enough = data.menu(4_500, 10);
        MenuView scarce = data.menu(5_000, 1);

        assertThat(status(as(member), order(line(enough, 3), line(scarce, 2)))).isEqualTo(409);

        assertThat(data.stockOf(enough)).isEqualTo(10);
        assertThat(data.stockOf(scarce)).isEqualTo(1);
    }

    @Test
    void 동시에_30명이_와도_재고만큼만_판다() {
        Member member = data.member(Grade.BASIC);
        MenuView menu = data.menu(4_500, 20);

        RestTestClient client = as(member);

        Map<Integer, Long> results = together(30, () -> status(client, order(line(menu, 1))));

        assertThat(results).isEqualTo(Map.of(201, 20L, 409, 10L));
        assertThat(data.stockOf(menu)).isZero();
    }

    @Test
    void 메뉴를_담은_순서가_달라도_서로_막지_않는다() {
        Member member = data.member(Grade.BASIC);
        MenuView a = data.menu(4_500, 100);
        MenuView b = data.menu(5_000, 100);
        List<Object> orders = List.of(order(line(a, 1), line(b, 1)), order(line(b, 1), line(a, 1)));
        RestTestClient client = as(member);

        Map<Integer, Long> results = together(40, i -> status(client, orders.get(i % 2)));

        assertThat(results).isEqualTo(Map.of(201, 40L));
    }

    @Test
    void 동시에_취소해도_재고는_한_번만_돌아온다() {
        Member member = data.member(Grade.BASIC);
        MenuView menu = data.menu(4_500, 5);
        RestTestClient client = as(member);
        Long id = client.post().uri("/api/orders").contentType(MediaType.APPLICATION_JSON).body(order(line(menu, 2)))
                .exchange().expectBody(OrderView.class).returnResult().getResponseBody().id();

        Map<Integer, Long> results = together(8, () -> client.post().uri("/api/orders/{id}/cancel", id)
                .exchange().returnResult().getStatus().value());

        assertThat(results).isEqualTo(Map.of(200, 1L, 409, 7L));
        assertThat(data.stockOf(menu)).isEqualTo(5);
    }

    private RestTestClient as(Member member) {
        return client.mutate().defaultHeader(HttpHeaders.AUTHORIZATION, data.bearer(member)).build();
    }

    private static int status(RestTestClient client, Object body) {
        return client.post().uri("/api/orders").contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange().returnResult().getStatus().value();
    }

    private static Map<Integer, Long> together(int count, Callable<Integer> call) {
        return together(count, i -> call.call());
    }

    private static Map<Integer, Long> together(int count, Numbered call) {
        try (var executor = Executors.newFixedThreadPool(count)) {
            var tasks = IntStream.range(0, count).<Callable<Integer>>mapToObj(i -> () -> call.call(i)).toList();
            return executor.invokeAll(tasks).stream().map(f -> f.resultNow())
                    .collect(Collectors.groupingBy(s -> s, Collectors.counting()));
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private interface Numbered {
        int call(int index) throws Exception;
    }

    private static Object order(Object... lines) {
        return Map.of("lines", List.of(lines));
    }

    private static Object line(MenuView menu, int quantity) {
        return Map.of("menuId", menu.id(), "quantity", quantity);
    }
}

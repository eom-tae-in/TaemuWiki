package cafe.monitoring;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import cafe.member.Grade;
import cafe.member.Member;
import cafe.menu.MenuService;
import cafe.menu.MenuView;
import cafe.order.OrderService;
import cafe.support.IntegrationTest;
import cafe.support.TestData;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class MonitoringTest {
    @Autowired RestTestClient client;
    @Autowired OrderService orders;
    @Autowired MenuService menus;
    @Autowired TestData data;
    @Autowired JdbcClient jdbc;
    @Autowired MeterRegistry meters;
    @Autowired TransactionTemplate transaction;
    @Autowired CacheManager caches;
    @LocalManagementPort int managementPort;

    @Test
    void 상태_화면은_관리_포트에만_있다() {
        String readiness = "/actuator/health/readiness";
        RestTestClient.bindToServer().baseUrl("http://localhost:" + managementPort).build()
                .get().uri(readiness).exchange().expectStatus().isOk();
        assertThat(client.get().uri(readiness).exchange().returnResult().getStatus()).isNotEqualTo(HttpStatus.OK);
    }

    @Test
    void 요청의_추적_번호가_편지에_적힌다() {
        Member member = data.member(Grade.BASIC);
        MenuView menu = data.menu(4_500, 10);
        String trace = "0af7651916cd43dd8448eb211c80319c";

        client.post().uri("/api/orders").header("Authorization", data.bearer(member)).header("traceparent", "00-" + trace + "-b7ad6b7169203331-01")
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("lines", List.of(Map.of("menuId", menu.id(), "quantity", 1))))
                .exchange().expectStatus().isCreated();

        assertThat(jdbc.sql("select traceparent from outbox where payload like ?").param("%\"memberId\":" + member.id() + ",%")
                .query(String.class).single()).startsWith("00-" + trace);
    }

    @Test
    void 커밋된_주문만_센다() {
        Member member = data.member(Grade.BASIC);
        double before = placed();

        List<OrderService.Item> items = List.of(new OrderService.Item(data.menu(4_500, 10).id(), 1));

        orders.createOrder(member.id(), items);
        transaction.executeWithoutResult(status -> {
            orders.createOrder(member.id(), items);
            status.setRollbackOnly();
        });

        assertThat(placed()).isEqualTo(before + 1);
    }

    @Test
    void 메뉴_목록은_잠깐만_기억한다() {
        caches.getCache("menus").clear();
        menus.menus();
        MenuView added = data.menu(4_500, 10);

        assertThat(menus.menus()).doesNotContain(added);                 // 방금 기억한 답
        await().atMost(3, SECONDS).untilAsserted(() -> assertThat(menus.menus()).contains(added));
    }

    private double placed() {
        var counter = meters.find("cafe.orders").tag("type", "PLACED").counter();
        return counter == null ? 0 : counter.count();
    }
}

package barista;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** 카페에 물어봐요. 손님의 것은 손님의 출입증으로만 물어요. 바리스타만의 특별한 열쇠는 없어요. */
@Component
class CafeApi {
    private final RestClient http;

    CafeApi(RestClient.Builder builder, CafeProperties properties) {
        var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build());
        requests.setReadTimeout(Duration.ofSeconds(3));
        this.http = builder.baseUrl(properties.url()).requestFactory(requests).build();
    }

    List<Menu> menus() {
        return http.get().uri("/api/menus").retrieve().body(new ParameterizedTypeReference<>() { });
    }

    List<Order> recentOrders(String token, int count) {
        return http.get().uri("/api/orders?size={count}", count).headers(h -> h.setBearerAuth(token))
                .retrieve().body(OrderPage.class).orders();
    }

    record Menu(long id, String name, int price) {
    }

    record Order(long id, String status, List<Line> lines, int finalPrice, String cancelReason, String orderedAt) {
        record Line(String menuName, int quantity) {
        }
    }

    record OrderPage(List<Order> orders) {
    }

    @ConfigurationProperties("barista.cafe")
    record CafeProperties(String url) {
    }
}

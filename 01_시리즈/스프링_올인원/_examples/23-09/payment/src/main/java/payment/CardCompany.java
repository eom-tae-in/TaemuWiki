package payment;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** 카드사와의 대화. 주문 번호가 곧 멱등 키라서, 같은 번호로 두 번 불러도 돈은 한 번만 나가요. */
@Component
class CardCompany {
    private final RestClient http;

    CardCompany(RestClient.Builder builder, CardProperties properties) {
        var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build());
        requests.setReadTimeout(properties.readTimeout());
        this.http = builder.baseUrl(properties.url()).requestFactory(requests).build();
    }

    Approval approve(long orderId, String billingKey, int amount) {
        return http.post().uri("/approvals").body(Map.of("orderNo", orderNo(orderId), "billingKey", billingKey, "amount", amount))
                .retrieve().onStatus(status -> status == HttpStatus.UNPROCESSABLE_CONTENT, (request, response) -> { })   // 거절은 오류가 아니라 대답
                .body(Approval.class);
    }

    /** 승인된 적이 없어도 불러요. 카드사가 "이 번호는 취소"라고 적어 둬서, 늦게 도착한 승인을 막아 줘요. */
    void cancel(long orderId) {
        http.post().uri("/cancels").body(Map.of("orderNo", orderNo(orderId))).retrieve().toBodilessEntity();
    }

    private static String orderNo(long orderId) {
        return "cafe-" + orderId;
    }

    record Approval(boolean approved, String reason) {
    }

    @ConfigurationProperties("payment.card")
    record CardProperties(String url, Duration connectTimeout, Duration readTimeout) {
    }
}

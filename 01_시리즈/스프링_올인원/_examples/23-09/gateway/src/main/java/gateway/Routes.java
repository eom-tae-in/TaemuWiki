package gateway;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.filter.Bucket4jFilterFunctions.rateLimit;
import static org.springframework.cloud.gateway.server.mvc.filter.CircuitBreakerFilterFunctions.circuitBreaker;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.caffeine.Bucket4jCaffeine;
import io.github.bucket4j.distributed.proxy.AsyncProxyManager;
import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/** 손님이 아는 주소는 이 문 하나예요. 안쪽이 몇 개로 나뉘어 있는지는 몰라도 돼요. 좁은 길을 먼저 적어요. */
@Configuration
class Routes {
    @Value("${gateway.cafe}") String cafe;
    @Value("${gateway.payment}") String payment;
    @Value("${gateway.barista}") String barista;

    /** 비밀번호를 마구 넣어 보는 걸 막아요. 한 주소에서 1분에 다섯 번까지. */
    @Bean
    @Order(1)
    RouterFunction<ServerResponse> login() {
        return route("login").POST("/login", http()).before(uri(cafe))
                .filter(rateLimit(limit -> limit.setCapacity(5).setPeriod(Duration.ofMinutes(1)).setKeyResolver(Routes::client)))
                .build();
    }

    /** 결제가 아파도 카페는 열려 있어요. */
    @Bean
    @Order(2)
    RouterFunction<ServerResponse> payment() {
        return route("payment").route(path("/api/payments/**"), http()).before(uri(payment))
                .filter(circuitBreaker("payment", URI.create("forward:/payment-unavailable")))
                .build();
    }

    @Bean
    @Order(3)
    RouterFunction<ServerResponse> paymentUnavailable() {
        return RouterFunctions.route().route(request -> request.path().equals("/payment-unavailable"), request ->
                ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE).header("Retry-After", "10")
                        .body(ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "결제 내역을 잠시 볼 수 없어요. 주문은 안전해요")))
                .build();
    }

    /** 대답은 천천히 흘러나와요. */
    @Bean
    @Order(4)
    RouterFunction<ServerResponse> barista() {
        return route("barista").route(path("/api/chats/**", "/api/reviews", "/mcp"), http()).before(uri(barista)).build();
    }

    @Bean
    @Order(5)
    RouterFunction<ServerResponse> cafe() {
        return route("cafe").route(path("/**").and(path("/error").negate()), http()).before(uri(cafe)).build();
    }

    @Bean
    AsyncProxyManager<String> buckets() {
        return Bucket4jCaffeine.<String>builderFor(Caffeine.newBuilder().maximumSize(100_000)).build().asAsync();
    }

    private static String client(ServerRequest request) {
        return request.remoteAddress().orElseThrow().getAddress().getHostAddress();
    }
}

package bike;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.filter.RetryFilterFunctions.retry;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

import java.net.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.function.*;

/** 모든 API의 문. 토큰을 확인하고, 누구인지 머리에 적어 안으로 넘겨요 */
@Configuration @ConditionalOnProperty(name = "role", havingValue = "gateway")
class Gateway {
    /** 안쪽 앱을 부르는 연결. 앱 하나에 몇 개까지 쓸지 직접 정해요. 안 정하면 라이브러리의 기본값인 다섯 개예요 */
    @Bean ClientHttpRequestFactory client(@Value("${gateway.pool}") int most, @Value("${spring.http.clients.connect-timeout}") Duration connect, @Value("${spring.http.clients.read-timeout}") Duration read, @Value("${gateway.life}") int life) {
        java.security.Security.setProperty("networkaddress.cache.ttl", "1");        // 새로 켜진 앱의 주소를 1초 안에 알아채요
        var how = ConnectionConfig.custom().setConnectTimeout(Timeout.of(connect)).setSocketTimeout(Timeout.of(read));
        if (life > 0) how.setTimeToLive(TimeValue.ofMilliseconds(life));            // 연결을 이만큼만 쓰고 새로 맺어요. 늘어난 앱에도 가게요
        var pool = PoolingHttpClientConnectionManagerBuilder.create().setDnsResolver(new Spread()).setMaxConnPerRoute(most).setMaxConnTotal(most * 3).setDefaultConnectionConfig(how.build()).build();
        var factory = new HttpComponentsClientHttpRequestFactory(HttpClients.custom().setConnectionManager(pool).disableAutomaticRetries().disableRedirectHandling().disableCookieManagement().build());
        factory.setConnectionRequestTimeout(Duration.ofSeconds(1));                // 빈 연결을 기다리는 한도
        return factory;
    }

    /** 연결을 맺을 때마다 앱 하나를 아무렇게나 골라요. 쿠버네티스의 서비스가 하는 일을 흉내 내요 */
    static class Spread extends SystemDefaultDnsResolver {
        @Override public InetAddress[] resolve(String host) throws UnknownHostException {
            var all = Arrays.asList(super.resolve(host)); Collections.shuffle(all); return all.toArray(InetAddress[]::new);
        }
    }

    /** 서명을 확인할 공개 열쇠는 회원 서비스에서 한 번 받아 외워 둬요 */
    @Bean JwtDecoder decoder(@Value("${at.user}") String user) {
        var d = NimbusJwtDecoder.withJwkSetUri(user + "/keys").build();
        d.setJwtValidator(JwtValidators.createDefaultWithIssuer("bike"));           // 서명과 기간에 더해 만든 곳도 봐요
        return d;
    }

    @Bean RouterFunction<ServerResponse> login(@Value("${at.user}") String user) { return route("login").route(path("/login"), http()).before(uri(user)).build(); }

    /** 보기는 두 번 해도 되는 일이라, 못 받으면 한 번 더 물을 수 있어요 */
    @Bean RouterFunction<ServerResponse> stations(@Value("${gateway.retry}") boolean again, @Value("${at.station}") String station) {
        var r = route("stations").route(path("/stations/**"), http()).before(uri(station));
        return (again ? r.filter(retry(c -> c.setRetries(1).addExceptions(ResourceAccessException.class))) : r).build();        // 답이 안 온 것은 기본으로는 다시 안 물어서 직접 더해요
    }

    @Bean RouterFunction<ServerResponse> rentals(JwtDecoder decoder, @Value("${gateway.limit}") int limit) {
        var seats = new Semaphore(limit > 0 ? limit : Integer.MAX_VALUE);          // 대여 서비스에서 함께 기다릴 수 있는 수
        return route("rentals").route(path("/rentals/**"), http()).before(uri("http://rental:8080")).filter((request, next) -> {
            if (!seats.tryAcquire()) return ServerResponse.status(503).header("Retry-After", "3").body("지금은 사람이 많아요");
            try { return next.handle(request); } finally { seats.release(); }
        }).filter((request, next) -> named(decoder, request, next)).build();
    }

    /** 자전거 하나 보기. 로그인한 손님만 봐요 */
    @Bean RouterFunction<ServerResponse> bikes(JwtDecoder decoder, @Value("${at.station}") String station) {
        return route("bikes").route(path("/bikes/**"), http()).before(uri(station)).filter((request, next) -> named(decoder, request, next)).build();
    }

    /** 토큰을 확인하고, 안쪽에는 토큰 대신 손님의 이름만 넘겨요 */
    static ServerResponse named(JwtDecoder decoder, ServerRequest request, HandlerFunction<ServerResponse> next) throws Exception {
        var head = request.headers().firstHeader("Authorization");
        if (head == null || !head.startsWith("Bearer ")) return ServerResponse.status(HttpStatus.UNAUTHORIZED).body("로그인이 필요해요");
        try {
            var token = decoder.decode(head.substring(7));
            return next.handle(ServerRequest.from(request).headers(h -> { h.remove("Authorization"); h.set("X-User", token.getSubject()); }).build());
        } catch (JwtException e) { return ServerResponse.status(HttpStatus.UNAUTHORIZED).body("토큰을 믿을 수 없어요"); }
    }
}

package lab;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.httpcomponents.hc5.PoolingHttpClientConnectionManagerMetricsBinder;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

/** 대여와 결제를 한 앱으로 만들었어요. ROLE로 이름만 달리해서 둘을 켜요 */
@SpringBootApplication
@RestController
class App {
    static final org.slf4j.Logger log = LoggerFactory.getLogger("ride");
    final Map<String, Integer> slow = new ConcurrentHashMap<>();   // 일부러 늦추는 시간(ms)
    final JdbcClient db;
    final RestClient pay;

    App(JdbcClient db, RestClient pay) { this.db = db; this.pay = pay; }

    @Bean
    static RestClient pay(RestClient.Builder builder, MeterRegistry registry) {
        var pool = PoolingHttpClientConnectionManagerBuilder.create().setMaxConnPerRoute(20).setMaxConnTotal(20)
                .setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(1)).setSocketTimeout(Timeout.ofSeconds(3)).build()).build();
        new PoolingHttpClientConnectionManagerMetricsBinder(pool, "pay").bindTo(registry);     // 풀을 지표로 내보내요
        var http = HttpClients.custom().setConnectionManager(pool).disableAutomaticRetries()
                .setDefaultRequestConfig(RequestConfig.custom().setConnectionRequestTimeout(Timeout.ofSeconds(1)).build()).build();
        return builder.baseUrl("http://pay:8080").requestFactory(new HttpComponentsClientHttpRequestFactory(http)).build();
    }

    void nap(String what) throws InterruptedException { Thread.sleep(slow.getOrDefault(what, 0)); }

    // 자전거 보기: DB만 써요
    @GetMapping("/bikes/{id}")
    Map<String, Object> bike(@PathVariable int id) {
        return db.sql("SELECT id, name, SLEEP(?) AS s FROM bike WHERE id = ?").params(slow.getOrDefault("db", 0) / 1000.0, id).query().singleRow();
    }

    // 빌리기: DB를 쓰고 결제를 불러요
    @PostMapping("/rentals/{id}")
    Map<String, Object> rent(@PathVariable int id) {
        var bike = bike(id);
        log.info("대여 {} 결제 부름", id);
        var paid = pay.post().uri("/payments/{id}", id).retrieve().body(Map.class);
        log.info("대여 {} 끝", id);
        return Map.of("bike", bike.get("name"), "paid", paid);
    }

    // 결제: 30ms쯤 걸려요
    @PostMapping("/payments/{id}")
    Map<String, Object> pay(@PathVariable int id) throws InterruptedException {
        Thread.sleep(30);
        nap("pay");
        if (id == 7) nap("bike7");                 // 7번 자전거만 늦추기
        log.info("결제 {} 끝", id);
        return Map.of("ok", true);
    }

    // 일부러 늦추기: /slow/pay?ms=800
    @PostMapping("/slow/{what}")
    void slow(@PathVariable String what, @RequestParam int ms) { slow.put(what, ms); }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

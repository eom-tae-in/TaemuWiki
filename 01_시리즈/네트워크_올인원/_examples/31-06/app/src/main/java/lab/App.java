package lab;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.binder.MeterBinder;
import io.micrometer.core.instrument.config.MeterFilter;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

/** 내가 만든 지표 셋(빌린 수, 빌리는 데 걸린 시간, 남은 자전거)과 이름표를 고르는 실험 */
@SpringBootApplication
@RestController
class App {
    final AtomicInteger left = new AtomicInteger(1_000);                      // 남은 자전거. 필드라서 사라지지 않아요
    final Meter.MeterProvider<Counter> taken;
    final Meter.MeterProvider<Timer> took;
    final RestClient pay;
    final String tag;
    final MeterRegistry registry;

    App(MeterRegistry registry, RestClient.Builder builder, @Value("${ride.tag}") String tag) {
        this.tag = tag;
        this.registry = registry;
        this.pay = builder.baseUrl("http://localhost:8080").build();
        taken = Counter.builder("rental.taken").description("빌린 수").withRegistry(registry);
        took = Timer.builder("rental.take").description("빌리는 데 걸린 시간").withRegistry(registry);
    }

    @Bean
    MeterBinder bikes() { return registry -> Gauge.builder("bikes.left", left, AtomicInteger::get).description("남은 자전거").register(registry); }

    // 이름표의 값이 100가지를 넘으면 더는 만들지 않아요. ride.cap=true일 때만
    @Bean
    @ConditionalOnProperty(name = "ride.cap", havingValue = "true")
    static MeterFilter cap() { return MeterFilter.maximumAllowableTags("rental.take", "by", 100, MeterFilter.deny()); }

    @PostMapping("/rentals/{bike}")
    Map<String, Object> rent(@PathVariable int bike, @RequestParam(defaultValue = "hourly") String plan, @RequestParam(defaultValue = "0") int user) {
        var by = switch (tag) { case "bike" -> "" + bike; case "user" -> "" + user; default -> plan; };
        return took.withTag("by", by).record(() -> {
            taken.withTag("plan", plan).increment();
            return Map.of("bike", bike, "left", left.decrementAndGet());
        });
    }

    @GetMapping("/pay/{id}")
    String pay(@PathVariable int id) { return "ok"; }

    // 같은 주소를 두 가지로 불러요. 틀을 넘기면 하나로, 이어 붙이면 주소마다 따로 세어져요
    @PostMapping("/call/{how}/{id}")
    String call(@PathVariable String how, @PathVariable int id) {
        return how.equals("template") ? pay.get().uri("/pay/{id}", id).retrieve().body(String.class) : pay.get().uri("/pay/" + id).retrieve().body(String.class);
    }

    // 아무도 붙잡지 않는 값으로 Gauge를 만들어요. 메모리를 치우면 사라져요
    @PostMapping("/forget")
    void forget() { registry.gauge("bikes.forgotten", new AtomicInteger(1_000)); }

    @PostMapping("/gc")
    void gc() { System.gc(); }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

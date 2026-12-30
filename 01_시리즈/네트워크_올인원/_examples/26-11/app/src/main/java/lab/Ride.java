package lab;

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletResponse;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
class Ride {
    static final String ME = System.getenv().getOrDefault("HOSTNAME", "ride");
    final ApplicationContext app;
    Ride(ApplicationContext app) { this.app = app; }

    // ms만큼 걸리는 요청
    @GetMapping("/rides/{id}")
    Map<String, Object> ride(@PathVariable int id, @RequestParam(defaultValue = "50") long ms) throws InterruptedException {
        Thread.sleep(ms);
        return Map.of("id", id, "by", ME);
    }

    // "저는 다시 켜야 나아요"라고 스스로 알려요. liveness가 실패하기 시작해요
    @PostMapping("/stuck")
    void stuck() { AvailabilityChangeEvent.publish(app, LivenessState.BROKEN); }

    // 곧 꺼져요. 5초 동안 답마다 "이 연결은 그만 써 주세요"를 붙여요 (쿠버네티스의 preStop이 불러요)
    volatile boolean leaving;
    @GetMapping("/drain")
    void drain() throws InterruptedException { leaving = true; Thread.sleep(5000); }

    @Bean
    Filter askToLeave() {
        return (request, response, next) -> {
            if (leaving) ((HttpServletResponse) response).setHeader("Connection", "close");
            next.doFilter(request, response);
        };
    }

    // DB에 연결되는지 (여기서는 db라는 서비스의 80번)
    @Bean
    HealthIndicator db() {
        return () -> {
            try (var s = new Socket()) { s.connect(new InetSocketAddress("db", 80), 500); return Health.up().build(); }
            catch (Exception e) { return Health.down().withDetail("error", e.toString()).build(); }
        };
    }

    public static void main(String[] args) { SpringApplication.run(Ride.class, args); }
}

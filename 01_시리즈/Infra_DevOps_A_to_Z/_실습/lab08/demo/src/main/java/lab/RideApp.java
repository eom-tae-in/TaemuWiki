package lab;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class RideApp {
    public static void main(String[] args) {
        SpringApplication.run(RideApp.class, args);
    }
}

@RestController
class MapController {
    private final String release;
    private final boolean enabled;
    private final MeterRegistry meters;

    MapController(@Value("${lab.release}") String release,
                  @Value("${lab.map-enabled}") boolean enabled,
                  MeterRegistry meters) {
        this.release = release;
        this.enabled = enabled;
        this.meters = meters;
    }

    @GetMapping(value = "/api/bikes/B17", produces = "text/plain")
    ResponseEntity<String> map() {
        meters.counter("lab.map.requests", "outcome", enabled ? "ok" : "failed").increment();
        if (!enabled) {
            return ResponseEntity.status(503).body(release + " MAP_UNAVAILABLE");
        }
        return ResponseEntity.ok(release + " A:B17 AVAILABLE v7");
    }
}

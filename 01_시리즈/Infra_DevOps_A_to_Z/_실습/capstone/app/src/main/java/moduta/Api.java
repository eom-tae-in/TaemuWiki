package moduta;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.concurrent.Semaphore;
import org.slf4j.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

/** 이용자가 부르는 주소. 앞문은 /api/ 아래만 넘겨줘요. */
@RestController
@ConditionalOnProperty(name = "app.role", havingValue = "api")
class Api {
    record RideRequest(String userId, String region, String bikeId) { }
    record ReturnEvent(String eventId, String region, String rideId, String spot) { }

    private static final Logger log = LoggerFactory.getLogger(Api.class);
    private final Rides rides; private final Rewards rewards; private final App.Settings set; private final MeterRegistry meters;
    private final RestClient ai; private final Semaphore aiSlots;

    Api(Rides rides, Rewards rewards, App.Settings set, MeterRegistry meters) {
        this.rides = rides; this.rewards = rewards; this.set = set; this.meters = meters;
        this.ai = client(set.aiUrl(), set.aiTimeout()); this.aiSlots = new Semaphore(set.aiSlots());
        meters.gauge("ai.slots.free", aiSlots, Semaphore::availablePermits);
    }

    static RestClient client(String url, java.time.Duration timeout) {
        var http = java.net.http.HttpClient.newBuilder().version(java.net.http.HttpClient.Version.HTTP_1_1).connectTimeout(java.time.Duration.ofMillis(500)).build();
        var factory = new JdkClientHttpRequestFactory(http); factory.setReadTimeout(timeout);
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    @GetMapping(value = {"/api/bikes/{id}", "/api/regions/{region}/bikes/{id}"}, produces = "text/plain")
    ResponseEntity<String> map(@PathVariable(required = false) String region, @PathVariable String id) {
        if (!set.mapEnabled()) { count("map", region, "off"); log.warn("release={} region={} map refused: MAP_ENABLED=false", set.release(), region == null ? "A" : region); return ResponseEntity.status(503).body(set.release() + " MAP_UNAVAILABLE"); }
        var bike = rides.bike(region == null ? "A" : region, id);
        count("map", region, bike.isPresent() ? "ok" : "none");
        return bike.map(b -> ResponseEntity.ok(set.release() + " " + b)).orElse(ResponseEntity.status(404).body(set.release() + " NO_SUCH_BIKE"));
    }

    @PostMapping("/api/rides")
    ResponseEntity<Rides.Ride> ride(@RequestHeader("Idempotency-Key") String key, @RequestBody RideRequest q,
                                    @RequestHeader(value = "X-Lab-Fault", required = false) String fault) {
        var ride = rides.reserveOnce(rides, key, q.userId(), q.region(), q.bikeId());
        if (set.faults() && "die-after-commit".equals(fault)) Runtime.getRuntime().halt(137);       // 저장은 됐고 답은 못 보냄
        count("ride", q.region(), "ok");
        drawReceipt();
        return ResponseEntity.accepted().header("X-Release", set.release()).body(ride);
    }

    /** 저장은 이미 끝났어요. 이 일이 길어지면 이용자는 실패로 보고, 자물쇠는 열려요 (56장). */
    private void drawReceipt() {
        try { Thread.sleep(set.receiptTime()); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    @GetMapping("/api/rides/{id}")
    ResponseEntity<Rides.Ride> ride(@PathVariable String id) { return ResponseEntity.of(rides.find(id)); }

    @PostMapping("/api/returns")
    ResponseEntity<Map<String, String>> back(@RequestBody ReturnEvent e) {
        var outcome = rewards.receive(e.eventId(), e.region(), e.rideId(), e.spot());
        count("return", e.region(), outcome);
        return ResponseEntity.status(outcome.equals("DIFFERENT_BODY") ? 409 : 202).body(Map.of("event", e.eventId(), "result", outcome));
    }

    @GetMapping("/api/users/{id}/points")
    ResponseEntity<Map<String, Integer>> points(@PathVariable String id) { return ResponseEntity.of(rides.points(id).map(p -> Map.of("points", p))); }

    //#region photo
    /** 반납 사진 검사는 없어도 반납은 돼요. 자리가 없거나 늦으면 나중에 보자고 해요. */
    @PostMapping("/api/photos/check")
    ResponseEntity<Map<String, String>> photo(@RequestParam(defaultValue = "A") String region) {
        if (!aiSlots.tryAcquire()) { count("photo", region, "full"); return later("AI_BUSY"); }      // 자리는 넷뿐. 줄을 세우지 않아요
        try {
            var said = ai.post().uri("/ai/infer?region={r}", region).retrieve().body(String.class);
            count("photo", region, "ok");
            return ResponseEntity.ok(Map.of("result", said));
        } catch (RestClientException e) { count("photo", region, "late"); return later("AI_LATE"); }
        finally { aiSlots.release(); }
    }
    //#endregion photo
    private static ResponseEntity<Map<String, String>> later(String why) { return ResponseEntity.accepted().body(Map.of("result", "LATER", "why", why)); }

    @ExceptionHandler(Rides.Refused.class)
    ResponseEntity<Map<String, String>> refused(Rides.Refused e) { count("ride", null, e.getMessage()); return ResponseEntity.status(e.code).body(Map.of("error", e.getMessage())); }

    private void count(String what, String region, String outcome) { meters.counter("moduta.requests", "what", what, "region", region == null ? "-" : region, "outcome", outcome).increment(); }
}

package moduta;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

/** 진짜 자물쇠 대신이에요. 진짜 장치를 열지 않아요. 같은 명령 번호는 한 번만 실행해요. */
@RestController
@ConditionalOnProperty(name = "app.role", havingValue = "device")
class DeviceMock {
    private final Map<String, Long> tellAt = new ConcurrentHashMap<>();                              // 이 시각까지는 장치와 말이 안 통해요
    private final Map<String, String> seen = new ConcurrentHashMap<>(), opened = new ConcurrentHashMap<>();
    private volatile Duration delay; private volatile String mode = "ok";
    DeviceMock(App.Settings set) { delay = set.deviceDelay(); }

    @PostMapping("/device/unlock") String unlock(@RequestParam String command, @RequestParam String region, @RequestParam String bike) throws InterruptedException {
        if (mode.equals("lost")) { Thread.sleep(30_000); return "?"; }                             // 명령이 장치에 닿지 못함
        var said = seen.computeIfAbsent(command, c -> { opened.merge(region + ":" + bike, "1", (a, b) -> String.valueOf(Integer.parseInt(a) + 1)); return mode.equals("reject") ? "REJECTED" : "UNLOCKED"; });
        tellAt.putIfAbsent(command, System.currentTimeMillis() + delay.toMillis());
        Thread.sleep(delay);                                                                       // 열렸는데 답이 늦음
        return said;
    }
    @GetMapping("/device/commands/{id}") String ask(@PathVariable String id) { return mode.equals("lost") || System.currentTimeMillis() < tellAt.getOrDefault(id, 0L) ? "NO_ANSWER" : seen.getOrDefault(id, "NEVER_SEEN"); }
    @GetMapping("/device/opened") Map<String, String> opened() { return opened; }                  // 자전거마다 몇 번 열렸나
    @PostMapping("/device/lab") String lab(@RequestParam(defaultValue = "0") long delayMs, @RequestParam(defaultValue = "ok") String mode) { delay = Duration.ofMillis(delayMs); this.mode = mode; return mode + " " + delayMs + "ms"; }
}

/** 추론 서버 흉내. 한 번에 aiCost만큼 CPU를 써요. */
@RestController
@ConditionalOnProperty(name = "app.role", havingValue = "ai")
class AiMock {
    private final long cost;
    AiMock(App.Settings set) { cost = set.aiCost().toNanos(); }

    @PostMapping("/ai/infer") String infer(@RequestParam String region) {
        var cpu = java.lang.management.ManagementFactory.getThreadMXBean(); long t0 = cpu.getCurrentThreadCpuTime(), n = 1;
        while (cpu.getCurrentThreadCpuTime() - t0 < cost) n = n * 31 + 7;
        return n == 0 ? "?" : "BIKE_PARKED_OK";
    }
}

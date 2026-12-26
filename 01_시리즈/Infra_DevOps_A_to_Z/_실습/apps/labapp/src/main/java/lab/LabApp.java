package lab;

import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.availability.*;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.*;
import jakarta.annotation.PostConstruct;

/** 실습용 앱이에요. 늦게 켜지고, 느리게 답하고, CPU와 메모리를 쓰고, 일부러 고장 나게 할 수 있어요. 이런 주소를 진짜 서비스에 두면 안 돼요. */
@SpringBootApplication
public class LabApp {
    public static void main(String[] args) { SpringApplication.run(LabApp.class, args); }
}

@RestController
class LabController {
    private final String release, noteFile;
    private final Duration startDelay;
    private final ApplicationContext app;
    private final AtomicInteger busy = new AtomicInteger();
    private final List<byte[]> held = Collections.synchronizedList(new ArrayList<>());

    LabController(@Value("${lab.release}") String release, @Value("${lab.start-delay}") Duration startDelay,
                  @Value("${lab.note-file}") String noteFile, ApplicationContext app) {
        this.release = release; this.startDelay = startDelay; this.noteFile = noteFile; this.app = app;
    }

    @PostConstruct void slowStart() throws InterruptedException { Thread.sleep(startDelay); }          // 늦게 켜지는 앱 흉내

    @GetMapping("/who") String who() { return release + " " + System.getenv().getOrDefault("HOSTNAME", "-"); }

    //#region work
    @GetMapping("/work") String work(@RequestParam(defaultValue = "100") long ms) throws InterruptedException {
        int now = busy.incrementAndGet();
        try { Thread.sleep(ms); return release + " 끝냈어요 " + ms + "ms, 함께 처리하던 요청 " + now; }
        finally { busy.decrementAndGet(); }
    }
    //#endregion work

    @GetMapping("/burn") String burn(@RequestParam(defaultValue = "100") long ms) {                    // CPU를 ms만큼 써요
        long end = Thread.currentThread().threadId(), t0 = System.nanoTime(), n = 0;
        var cpu = java.lang.management.ManagementFactory.getThreadMXBean(); long c0 = cpu.getCurrentThreadCpuTime();
        while (cpu.getCurrentThreadCpuTime() - c0 < ms * 1_000_000) n += end;
        return "%s cpu %dms, 걸린 시간 %dms".formatted(release, ms, (System.nanoTime() - t0) / 1_000_000);
    }

    @PostMapping("/hold") String hold(@RequestParam int mb) {                                          // 힙을 잡고 안 놓아요
        for (int i = 0; i < mb; i++) held.add(new byte[1 << 20]);
        return "잡은 힙 " + held.size() + "MB";
    }

    @GetMapping("/note") String note() throws Exception { return noteFile.isBlank() ? "-" : Files.readString(Path.of(noteFile)).strip(); }

    @PostMapping("/ready") String ready(@RequestParam boolean up) {                                    // 준비 상태를 손으로 바꿔요
        AvailabilityChangeEvent.publish(app, up ? ReadinessState.ACCEPTING_TRAFFIC : ReadinessState.REFUSING_TRAFFIC); return "준비 " + up;
    }

    @PostMapping("/break") String breakIt() { AvailabilityChangeEvent.publish(app, LivenessState.BROKEN); return "생존 검사가 실패할 거예요"; }

    @PostMapping("/exit") void exit(@RequestParam(defaultValue = "1") int code) { Runtime.getRuntime().halt(code); }
}

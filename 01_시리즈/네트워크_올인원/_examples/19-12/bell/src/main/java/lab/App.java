package lab;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 주문 알림. 화면이 붙어 있으면 화면으로, 답이 없거나 안 붙어 있으면 푸시로 */
@SpringBootApplication @RestController
public class App {
    record Alert(int id, String user, String text) { }
    final Map<Integer, Alert> saved = new ConcurrentHashMap<>();                 // 실제 서비스라면 DB
    final Set<Integer> seen = ConcurrentHashMap.newKeySet();                     // 화면이 봤다고 답한 알림
    final Map<String, SseEmitter> screens = new ConcurrentHashMap<>();
    final ScheduledExecutorService later = Executors.newSingleThreadScheduledExecutor();
    @Value("${wait:3000}") long wait; volatile long t0;

    @GetMapping("/events") SseEmitter events(@RequestParam String user) {
        var screen = new SseEmitter(0L); screens.put(user, screen);
        screen.onCompletion(() -> screens.remove(user, screen)); screen.onError(e -> screens.remove(user, screen)); return screen;
    }
    @PostMapping("/seen") void seen(@RequestParam int id) { if (seen.add(id)) log(saved.get(id).user, "화면이 봤다고 답함"); }

    @PostMapping("/ready") void ready(@RequestParam String user) {
        var a = new Alert(saved.size() + 1, user, "음식이 준비됐어요"); saved.put(a.id, a);      // 저장이 먼저예요
        if (!toScreen(a)) { push(a, "붙어 있는 화면이 없음"); return; }
        later.schedule(() -> { if (!seen.contains(a.id)) push(a, "화면이 답하지 않음"); }, wait, TimeUnit.MILLISECONDS);
    }
    boolean toScreen(Alert a) {
        var screen = screens.get(a.user); if (screen == null) return false;
        try { screen.send(SseEmitter.event().id("" + a.id).data(a.text)); log(a.user, "화면으로 보냄"); return true; } catch (Exception gone) { return false; }
    }
    void push(Alert a, String why) { log(a.user, "푸시로 보냄 (" + why + ")"); }              // 실습이라 적기만 해요
    void log(String user, String what) { System.out.printf("%5.2f초 %-5s %s%n", (System.nanoTime() - t0) / 1e9, user, what); }
    @GetMapping("/hello") String hello() { return "안녕\n"; }
    @PostMapping("/start") void start() { t0 = System.nanoTime(); }
    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

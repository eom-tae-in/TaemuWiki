package lab;

import java.time.Duration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/** 같은 가게를 WebFlux로 만든 것 */
@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @GetMapping("/who") String who() { return Thread.currentThread().getName() + "\n"; }
    @GetMapping("/slow") Mono<String> slow(@RequestParam int ms) { return Mono.delay(Duration.ofMillis(ms)).map(x -> "ok\n"); }        // 안 막히는 기다림
    @GetMapping("/block") String block(@RequestParam int ms) throws InterruptedException { Thread.sleep(ms); return "ok\n"; }         // 막히는 기다림
    @GetMapping("/cpu") String cpu() { long x = 1; for (int i = 0; i < 50_000_000; i++) x = x * 6364136223846793005L + 1442695040888963407L; return x + "\n"; }
}

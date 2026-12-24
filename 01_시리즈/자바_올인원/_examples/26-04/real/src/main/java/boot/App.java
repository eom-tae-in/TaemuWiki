package boot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

record Hello(String message, String thread) {}

@RestController
class HelloController {
    @GetMapping("/hello")
    Hello hello(@RequestParam(defaultValue = "자바") String name) { return new Hello("안녕 " + name, Thread.currentThread().toString()); }
}

/** --lab.schedule=true 일 때만: 웹 서버 없이 @Scheduled만 있는 앱 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty("lab.schedule")
class Schedules {
    @Scheduled(fixedRate = 300) void tick() { System.out.println("tick " + (Thread.currentThread().isVirtual() ? "가상 스레드" : "플랫폼 스레드")); }
}

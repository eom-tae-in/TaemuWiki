package lab;

import java.util.concurrent.*;
import org.slf4j.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

/** 네 서비스가 같은 프로그램이에요. rental이 bike와 pay를 부르고, pay가 point를 불러요 */
@SpringBootApplication @RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    static final Logger log = LoggerFactory.getLogger("lab.app");
    final RestClient http, broken = RestClient.create();          // 손으로 만든 것은 번호를 안 넘겨요
    final AsyncTaskExecutor pool;
    App(RestClient.Builder builder, AsyncTaskExecutor pool) { http = builder.build(); this.pool = pool; }

    String call(RestClient c, String url) { return c.get().uri("http://" + url).retrieve().body(String.class); }

    @GetMapping("/rent/{id}") String rent(@PathVariable int id, @RequestParam(defaultValue = "false") boolean lose) {
        log.info("대여 {} 시작", id);
        call(http, "bike:8080/hold/" + id);
        call(lose ? broken : http, "pay:8080/pay/" + id);
        pool.submit(() -> log.info("대여 {} 문자 보냄", id));
        return "대여 " + id;
    }
    @GetMapping("/list") String list() {                          // 자전거 스무 대를 하나씩 물어요
        for (int i = 1; i <= 20; i++) call(http, "bike:8080/hold/" + i); return "스무 대";
    }
    @GetMapping("/hold/{id}") String hold(@PathVariable int id, @RequestHeader(required = false) String traceparent) throws Exception {
        log.info("자전거 {}  받은 헤더 traceparent: {}", id, traceparent); Thread.sleep(20); return "잡음";
    }
    @GetMapping("/pay/{id}") String pay(@PathVariable int id) throws Exception {
        log.info("결제 {}", id); Thread.sleep(50); call(http, "point:8080/add/" + id); return "결제함";
    }
    @GetMapping("/add/{id}") String add(@PathVariable int id) throws Exception {
        log.info("적립 {}", id); Thread.sleep(800); return "쌓음";
    }
}

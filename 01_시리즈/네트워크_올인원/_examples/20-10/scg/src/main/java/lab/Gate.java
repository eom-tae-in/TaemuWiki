package lab;

import java.util.Map;
import java.util.concurrent.Executors;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@SpringBootApplication
@RestController
public class Gate {
    private final RestClient http = RestClient.create();

    /** 주문과 회원을 동시에 물어 하나로 합쳐요. 합치는 일은 스프링이 해 주지 않아서 직접 써요. */
    @GetMapping("/home/{id}/{user}")
    Map<String, Object> home(@PathVariable int id, @PathVariable String user) throws Exception {
        try (var together = Executors.newVirtualThreadPerTaskExecutor()) {
            var order = together.submit(() -> ask("http://172.28.79.11:7200/orders/" + id));
            var guest = together.submit(() -> ask("http://172.28.79.12:7200/users/" + user));
            return Map.of("order", order.get(), "guest", guest.get());
        }
    }

    private Map<?, ?> ask(String url) { return http.get().uri(url).retrieve().body(Map.class); }

    public static void main(String[] args) { SpringApplication.run(Gate.class, args); }
}

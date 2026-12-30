package lab;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.net.URI;
import java.net.http.*;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

/** 요청이 어디까지 왔는지 답의 헤더에 적어요. X-Reached는 가장 깊이 간 곳, X-Times는 그곳에 닿은 시각이에요 */
@SpringBootApplication
@RestController
public class App implements WebMvcConfigurer {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    record Bike(int id, String name) { }

    @GetMapping("/bikes/{id}")
    Bike bike(@PathVariable int id, HttpServletResponse a) {
        reach(a, "controller");
        if (id == 500) throw new IllegalStateException("재고 서버가 답하지 않음");
        return new Bike(id, "roadster");
    }

    @PostMapping("/bikes")
    Bike add(@RequestBody Bike b, HttpServletResponse a) { reach(a, "controller"); return b; }

    /** --warm을 주면 준비됐다고 알리기 전에 스스로 500번 불러요. */
    @Bean @ConditionalOnProperty("warm")
    ApplicationRunner warmUp() {
        return args -> {
            var http = HttpClient.newHttpClient();
            var ask = HttpRequest.newBuilder(URI.create("http://localhost:8080/bikes/1")).build();
            for (int i = 0; i < 500; i++) http.send(ask, HttpResponse.BodyHandlers.ofString());
            System.out.println("데움");
        };
    }

    @Bean Filter gate() {
        return (q, a, next) -> {
            var out = (HttpServletResponse) a;
            reach(out, "filter");
            if ("bad".equals(((HttpServletRequest) q).getHeader("X-Key"))) { out.setStatus(403); return; }
            next.doFilter(q, a);
        };
    }

    @Override public void addInterceptors(InterceptorRegistry r) {
        r.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest q, HttpServletResponse a, Object handler) {
                if (q.getDispatcherType() == DispatcherType.REQUEST) reach(a, "interceptor");      // 오류 답을 만들러 다시 온 것은 빼요
                return true;
            }
        });
    }

    static void reach(HttpServletResponse a, String where) {
        a.setHeader("X-Reached", where);
        String before = a.getHeader("X-Times");
        a.setHeader("X-Times", (before == null ? "" : before + " ") + System.nanoTime());
    }
}

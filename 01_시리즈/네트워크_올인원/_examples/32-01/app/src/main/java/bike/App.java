package bike;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;

/** 공공자전거 플랫폼. 앱 하나로 만들고 ROLE로 할 일을 골라요: gateway, user, station, rental, live, after */
@SpringBootApplication @EnableScheduling @EnableFeignClients @RestController
public class App {
    static final Map<String, Integer> slow = new ConcurrentHashMap<>();          // 일부러 늦추는 시간(ms)

    static void nap(String what) { try { Thread.sleep(slow.getOrDefault(what, 0)); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** 실습에서만 써요: /slow/station?ms=800 */
    @PostMapping("/slow/{what}") void slow(@PathVariable String what, @RequestParam int ms) { slow.put(what, ms); }

    static volatile boolean leaving;

    /** 끄기 전에 부르면, 그 뒤의 답마다 "이 연결은 이번이 끝이에요"(Connection: close)를 붙여요 */
    @PostMapping("/leaving") void leaving() { leaving = true; }
    @Bean OncePerRequestFilter goodbye() { return new OncePerRequestFilter() {
        @Override protected void doFilterInternal(HttpServletRequest q, HttpServletResponse a, FilterChain next) throws ServletException, IOException { if (leaving) a.setHeader("Connection", "close"); next.doFilter(q, a); } }; }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

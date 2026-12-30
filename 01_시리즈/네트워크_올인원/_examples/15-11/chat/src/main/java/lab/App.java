package lab;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

/** WebSocket으로 자전거의 위치를 알려 주는 서버. 누구인지 확인하는 방법만 주소마다 달라요. */
@SpringBootApplication @EnableWebSocket @EnableScheduling
@RestController
public class App implements WebSocketConfigurer {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    static final Map<String, String> tickets = new ConcurrentHashMap<>();   // 한 번만 쓰는 표 → 이름
    final Talk talk; final JwtDecoder decoder;
    App(Talk talk, JwtDecoder decoder) { this.talk = talk; this.decoder = decoder; }

    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry r) {
        var cookie = new HttpSessionHandshakeInterceptor();                  // 로그인 세션의 값을 소켓으로 옮겨요
        r.addHandler(talk, "/ws/any").addInterceptors(cookie).setAllowedOriginPatterns("*");       // 나쁜 본보기
        r.addHandler(talk, "/ws/ours").addInterceptors(cookie).setAllowedOrigins("https://www.example.com");
        r.addHandler(talk, "/ws/token", "/ws/forever", "/ws/query").setAllowedOrigins("https://www.example.com");
    }

    @GetMapping("/login") String login(@RequestParam String name, HttpServletRequest q) {   // 비밀번호 확인은 15-03에서 했어요
        if (q.getSession(false) != null) q.changeSessionId(); q.getSession().setAttribute("user", name); return name + "님, 로그인했어요";
    }

    @GetMapping("/logout") String logout(HttpServletRequest q) {
        String id = q.getSession().getId(); q.getSession().invalidate();
        return "세션을 지우고 소켓 " + talk.closeAll(id) + "개를 닫았어요";
    }

    /** 토큰을 내면 30초 안에 한 번만 쓰는 표를 줘요. 주소에 적혀 기록에 남아도 다시 못 써요. */
    @PostMapping("/ticket") ResponseEntity<String> ticket(@RequestHeader("Authorization") String h) {
        try {
            String t = UUID.randomUUID().toString(); tickets.put(t, decoder.decode(h.substring(7)).getSubject());
            Thread.startVirtualThread(() -> { try { Thread.sleep(Duration.ofSeconds(30)); } catch (InterruptedException e) { } tickets.remove(t); });
            return ResponseEntity.ok(t);
        } catch (JwtException e) { return ResponseEntity.status(401).body("토큰이 맞지 않아요"); }
    }
}

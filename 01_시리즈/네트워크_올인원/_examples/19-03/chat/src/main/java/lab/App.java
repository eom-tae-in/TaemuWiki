package lab;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** 들어온 말을 붙어 있는 모두에게 전하는 채팅방. */
@SpringBootApplication
@EnableWebSocket
@RestController
public class App extends TextWebSocketHandler implements WebSocketConfigurer {
    final Set<WebSocketSession> room = ConcurrentHashMap.newKeySet();

    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(this, "/chat");          // 다른 사이트를 허락하려면 .setAllowedOrigins("https://www.example.com")
    }
    @Value("${max:8192}") int max;                   // 받아 줄 글의 크기. 8,192바이트는 Tomcat의 기본값
    @Override public void afterConnectionEstablished(WebSocketSession me) { me.setTextMessageSizeLimit(max); room.add(me); }
    @Override public void afterConnectionClosed(WebSocketSession me, CloseStatus status) { room.remove(me); }

    @Override protected void handleTextMessage(WebSocketSession me, TextMessage message) throws Exception {
        for (var guest : room) {
            synchronized (guest) { guest.sendMessage(message); }   // 한 손님에게 두 스레드가 함께 쓰면 안 돼요
        }
    }

    @GetMapping("/hello") String hello() { return "안녕\n"; }
    @GetMapping(path = "/", produces = "text/html") String page() { return "<!doctype html><title>채팅</title>"; }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

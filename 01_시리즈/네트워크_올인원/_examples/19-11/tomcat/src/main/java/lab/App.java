package lab;

import java.lang.management.ManagementFactory;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

/** 붙어만 있는 손님을 많이 받는 서버(Tomcat). /heap은 GC 뒤에 쓰는 힙, /shout는 모두에게 한 마디. --buffer=메시지를 모으는 버퍼의 크기 */
@SpringBootApplication @EnableWebSocket @RestController
public class App extends TextWebSocketHandler implements WebSocketConfigurer {
    final Set<WebSocketSession> guests = ConcurrentHashMap.newKeySet();
    @Bean ServletServerContainerFactoryBean sizes(@Value("${buffer:8192}") int size) {
        var c = new ServletServerContainerFactoryBean(); c.setMaxTextMessageBufferSize(size); c.setMaxBinaryMessageBufferSize(size); return c; }
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry r) { r.addHandler(this, "/live").setAllowedOrigins("*"); }   // 실습용
    @Override public void afterConnectionEstablished(WebSocketSession s) { guests.add(s); }
    @Override public void afterConnectionClosed(WebSocketSession s, CloseStatus c) { guests.remove(s); }
    @GetMapping("/hello") String hello() { return "안녕\n"; }
    @GetMapping("/heap") String heap() { System.gc(); return guests.size() + " " + ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }
    @GetMapping("/shout") String shout() {
        long t = System.nanoTime(); var m = new TextMessage("x".repeat(200));
        for (var g : guests) try { g.sendMessage(m); } catch (Exception gone) { }      // 한 스레드가 차례로
        return "" + (System.nanoTime() - t) / 1_000_000;
    }
    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

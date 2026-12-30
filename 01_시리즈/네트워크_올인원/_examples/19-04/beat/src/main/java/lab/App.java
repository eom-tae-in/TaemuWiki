package lab;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** 주기적으로 핑을 보내고, 퐁이 끊긴 손님을 내보내는 채팅방. */
@SpringBootApplication
@EnableWebSocket
@EnableScheduling
@RestController
public class App extends TextWebSocketHandler implements WebSocketConfigurer {
    final Map<WebSocketSession, Instant> heard = new ConcurrentHashMap<>();   // 손님마다 마지막으로 소리를 들은 때
    @Value("${beat:0}") long beat;                                            // 핑의 간격(ms). 0이면 안 보내요

    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) { registry.addHandler(this, "/chat"); }

    @Override public void afterConnectionEstablished(WebSocketSession me) { heard.put(me, Instant.now()); log("들어옴"); }
    @Override protected void handlePongMessage(WebSocketSession me, PongMessage pong) { heard.replace(me, Instant.now()); }
    @Override protected void handleTextMessage(WebSocketSession me, TextMessage message) throws Exception { heard.replace(me, Instant.now()); me.sendMessage(message); }
    @Override public void afterConnectionClosed(WebSocketSession me, CloseStatus why) { if (heard.remove(me) != null) log("나감 " + why.getCode()); }

    @Scheduled(fixedDelay = 200)
    void beat() {
        if (beat == 0) return;
        for (var one : heard.entrySet()) {
            var me = one.getKey(); long quiet = Duration.between(one.getValue(), Instant.now()).toMillis();
            try {
                if (quiet > beat * 5 / 2) {                                   // 두 번 넘게 답이 없어요
                    heard.remove(me); log("소리가 끊겨 내보냄, %.1f초 조용".formatted(quiet / 1000.0));
                    me.close(CloseStatus.SESSION_NOT_RELIABLE);
                } else if (due(me)) {
                    me.sendMessage(new PingMessage());                        // 브라우저가 알아서 퐁으로 답해요
                    me.sendMessage(new TextMessage("beat"));                  // 자바스크립트는 핑을 못 봐서 글자도 보내요
                }
            } catch (Exception e) { log("보내다 실패: " + e.getMessage()); }
        }
    }
    final Map<WebSocketSession, Long> sent = new ConcurrentHashMap<>();
    boolean due(WebSocketSession me) { long now = System.currentTimeMillis(); if (now - sent.getOrDefault(me, 0L) < beat) return false; sent.put(me, now); return true; }

    /** 앱이 꺼질 때 손님에게 까닭을 말해 줘요. */
    @EventListener(ContextClosedEvent.class)
    void bye() {
        if (!sayBye) return;
        for (var me : heard.keySet()) try { me.close(CloseStatus.SERVICE_RESTARTED); } catch (Exception e) { }
    }
    @Value("${bye:false}") boolean sayBye;

    static final long START = System.currentTimeMillis();
    static void log(String what) { System.out.printf("%5.1f초 %s%n", (System.currentTimeMillis() - START) / 1000.0, what); }

    @GetMapping("/guests") String guests() { return heard.size() + "명\n"; }
    @GetMapping("/hello") String hello() { return "안녕\n"; }
    @GetMapping(path = "/", produces = "text/html") String page() { return "<!doctype html><title>채팅</title>"; }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}

package bike;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.*;
import org.springframework.web.socket.server.HandshakeInterceptor;

/** 지도 화면이 붙어 있는 WebSocket. Redis가 알려 준 것을 붙어 있는 모두에게 보내요 */
@Configuration @RestController @EnableWebSocket @ConditionalOnProperty(name = "role", havingValue = "live")
class Live extends TextWebSocketHandler implements WebSocketConfigurer {
    final Set<WebSocketSession> screens = ConcurrentHashMap.newKeySet(); volatile boolean leaving;

    /** 떠나는 중이면 새 화면에 503으로 답해요. 앞의 프록시가 다른 서버로 보내요 */
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry r) {
        r.addHandler(this, "/ws").setAllowedOriginPatterns("*").addInterceptors(new HandshakeInterceptor() {
            public boolean beforeHandshake(ServerHttpRequest q, ServerHttpResponse a, WebSocketHandler h, Map<String, Object> m) { if (leaving) a.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE); return !leaving; }
            public void afterHandshake(ServerHttpRequest q, ServerHttpResponse a, WebSocketHandler h, Exception e) { }
        });
    }
    /** 끄기 전에 부르면, 붙어 있는 화면을 이만큼의 초에 고르게 나눠 "다른 서버로 가세요"(1001)라고 닫아요 */
    @PostMapping("/leave") String leave(@RequestParam int sec) throws Exception {
        leaving = true; var all = List.copyOf(screens);
        for (var s : all) { Thread.sleep(java.time.Duration.ofNanos(sec * 1_000_000_000L / all.size())); try { s.close(CloseStatus.GOING_AWAY); } catch (Exception e) { screens.remove(s); } }
        return all.size() + "개를 보냈어요";
    }
    @Override public void afterConnectionEstablished(WebSocketSession s) { screens.add(new ConcurrentWebSocketSessionDecorator(s, 2000, 64 * 1024)); }
    @Override public void afterConnectionClosed(WebSocketSession s, CloseStatus c) { screens.removeIf(x -> x.getId().equals(s.getId())); }

    /** 주소의 ?area=7 이 그 화면이 보는 칸이에요. 없으면 모두 받아요 */
    static String area(WebSocketSession s) { var q = s.getUri().getQuery(); return q != null && q.startsWith("area=") ? q.substring(5) : ""; }

    void send(WebSocketSession s, byte[] body) { try { s.sendMessage(new TextMessage(body)); } catch (Exception e) { screens.remove(s); } }

    @Bean static RedisMessageListenerContainer listen(RedisConnectionFactory redis, Live live) {
        var c = new RedisMessageListenerContainer(); c.setConnectionFactory(redis);
        c.addMessageListener((m, p) -> live.screens.forEach(s -> live.send(s, m.getBody())), new ChannelTopic("live"));
        c.addMessageListener((m, p) -> { var no = new String(m.getChannel()).substring(5); live.screens.forEach(s -> { if (area(s).equals(no)) live.send(s, m.getBody()); }); }, new PatternTopic("area:*"));
        return c;
    }
}

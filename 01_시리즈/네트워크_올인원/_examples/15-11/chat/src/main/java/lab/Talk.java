package lab;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** 소켓마다 누구인지와 언제까지인지를 기억하고, 1초마다 보내기 전에 다시 봐요. */
@Component
class Talk extends TextWebSocketHandler {
    static final CloseStatus LOGIN = new CloseStatus(3000, "login");         // IANA에 등록된 "Unauthorized"
    static class Who { WebSocketSession s; String name; Instant until, opened = Instant.now(); int n; }

    final Map<String, Who> all = new ConcurrentHashMap<>(); final JwtDecoder decoder;
    Talk(JwtDecoder decoder) { this.decoder = decoder; }

    @Override public void afterConnectionEstablished(WebSocketSession raw) throws Exception {
        Who w = new Who(); w.s = new ConcurrentWebSocketSessionDecorator(raw, 1000, 64 * 1024); all.put(raw.getId(), w);
        String path = raw.getUri().getPath();
        if (path.equals("/ws/any") || path.equals("/ws/ours")) enter(w, (String) raw.getAttributes().get("user"), Instant.MAX);
        if (path.equals("/ws/query")) {
            var q = UriComponentsBuilder.fromUri(raw.getUri()).build().getQueryParams();
            if (q.containsKey("ticket")) enter(w, App.tickets.remove(q.getFirst("ticket")), Instant.now().plusSeconds(300));
            else token(w, q.getFirst("token"));
        }
    }   // /ws/token과 /ws/forever는 첫 메시지를 기다려요

    @Override protected void handleTextMessage(WebSocketSession raw, TextMessage m) throws Exception {
        Who w = all.get(raw.getId()); if (w != null && m.getPayload().startsWith("token ")) token(w, m.getPayload().substring(6));
    }

    void token(Who w, String text) throws IOException {
        try {
            Jwt t = decoder.decode(text);
            if (w.name != null && !w.name.equals(t.getSubject())) { w.s.close(LOGIN); return; }   // 도중에 다른 사람으로 못 바꿔요
            enter(w, t.getSubject(), w.s.getUri().getPath().equals("/ws/forever") ? Instant.MAX : t.getExpiresAt());
        } catch (JwtException | IllegalArgumentException e) { w.s.close(LOGIN); }
    }

    void enter(Who w, String name, Instant until) throws IOException {
        if (name == null) { w.s.close(LOGIN); return; }
        boolean again = w.name != null; w.name = name; w.until = until;
        w.s.sendMessage(new TextMessage(again ? name + "님, 연장했어요" : name + "님, 안녕하세요"));
    }

    @Scheduled(fixedRate = 1000) void every() {
        Instant now = Instant.now();
        for (Who w : all.values()) try {
            if (w.name == null) { if (now.isAfter(w.opened.plusSeconds(3))) w.s.close(LOGIN); }   // 3초 안에 토큰을 안 보냄
            else if (now.isAfter(w.until)) w.s.close(LOGIN);                                       // 토큰이 만료됨
            else w.s.sendMessage(new TextMessage("위치 " + ++w.n));
        } catch (IOException | IllegalStateException e) { all.remove(w.s.getId()); }
    }

    /** 로그아웃한 세션으로 연 소켓을 모두 닫아요. */
    int closeAll(String httpSession) {
        int n = 0;
        for (Who w : all.values()) if (httpSession.equals(w.s.getAttributes().get("HTTP.SESSION.ID"))) try { w.s.close(LOGIN); n++; } catch (IOException e) { }
        return n;
    }

    @Override public void afterConnectionClosed(WebSocketSession raw, CloseStatus c) { all.remove(raw.getId()); }
}

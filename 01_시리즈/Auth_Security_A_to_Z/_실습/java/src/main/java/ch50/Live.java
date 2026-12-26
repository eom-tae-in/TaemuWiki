package ch50;

import static kit.Kit.*;

import java.lang.reflect.Type;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.messaging.*;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.*;
import org.springframework.messaging.simp.config.*;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.messaging.support.*;
import org.springframework.security.authorization.*;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.messaging.access.intercept.*;
import org.springframework.security.messaging.context.SecurityContextChannelInterceptor;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.*;
import org.springframework.web.socket.messaging.*;
import ride.*;

/** 지역 소식을 실시간으로 받는 연결. 연결할 때, 구독할 때, 보낼 때, 기한이 됐을 때를 따로 확인해요. */
public class Live {
    /** 지금 상태. 진짜라면 업무 DB예요. */
    static final Set<String> MEMBERS = ConcurrentHashMap.newKeySet(), OUT = ConcurrentHashMap.newKeySet();   // "u1:A", 로그아웃한 기기

    @Boot @Import({Keys.class, ErrorDoor.class, Lines.class, Broker.class}) static class App {
        @Bean @Order(1) SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
    }

    // #region lines
    /** 열린 연결 하나. 누가, 어느 기기로, 언제까지인지 함께 적어요. */
    record Line(WebSocketSession socket, String who, String device, Instant until) {
        boolean ok(Instant now) {
            return now.isBefore(until) && !OUT.contains(device);
        }
    }
    @Component static class Lines {
        final Map<String, Line> open = new ConcurrentHashMap<>();
        final ScheduledExecutorService clock = Executors.newScheduledThreadPool(1);

        void add(WebSocketSession s) {
            Jwt t = ((JwtAuthenticationToken) s.getPrincipal()).getToken();
            var line = new Line(s, t.getSubject(), t.getClaim("device"),
                    t.getExpiresAt());
            open.put(s.getId(), line);
            long left = Duration.between(Instant.now(), line.until()).toMillis();
            clock.schedule(() -> close(line, EXPIRED), left, TimeUnit.MILLISECONDS);
        }
        void logout(String device) {
            OUT.add(device);
            open.values().stream().filter(l -> l.device().equals(device))
                    .forEach(l -> close(l, LOGGED_OUT));
        }
        void close(Line line, CloseStatus why) {
            try { line.socket().close(why); }                // 이미 닫혔으면 아무 일도 없어요
            catch (java.io.IOException gone) { }
        }
    }
    static final CloseStatus EXPIRED = new CloseStatus(4401, "token expired");
    static final CloseStatus LOGGED_OUT = new CloseStatus(4403, "logged out");
    // #endregion

    static boolean guard;                 // 보낼 때와 기한의 확인을 켤지
    @Configuration @EnableWebSocketMessageBroker static class Broker implements WebSocketMessageBrokerConfigurer {
        final Lines lines; final org.springframework.beans.factory.ObjectProvider<AbstractSubscribableChannel> channels; Broker(Lines l, org.springframework.beans.factory.ObjectProvider<AbstractSubscribableChannel> c) { lines = l; channels = c; }
        @Override public void registerStompEndpoints(StompEndpointRegistry r) { r.addEndpoint("/live"); }
        @Override public void configureMessageBroker(MessageBrokerRegistry r) { r.enableSimpleBroker("/topic"); r.setApplicationDestinationPrefixes("/app"); }
        @Override public void configureWebSocketTransport(WebSocketTransportRegistration r) {
            r.addDecoratorFactory(h -> new WebSocketHandlerDecorator(h) {
                @Override public void afterConnectionEstablished(WebSocketSession s) throws Exception { if (guard) lines.add(s); else lines.open.put(s.getId(), new Line(s, s.getPrincipal().getName(), "?", Instant.MAX)); super.afterConnectionEstablished(s); }
                @Override public void afterConnectionClosed(WebSocketSession s, CloseStatus c) throws Exception { lines.open.remove(s.getId()); super.afterConnectionClosed(s, c); }
            });
        }
        // #region inbound
        /** 들어오는 메시지의 규칙. 구독은 그 지역 소속만, 나머지는 모두 거절해요. */
        static AuthorizationManager<Message<?>> rules() {
            return MessageMatcherDelegatingAuthorizationManager.builder()
                    .nullDestMatcher().authenticated()              // 연결, 끊기, 심장 박동
                    .simpSubscribeDestMatchers("/topic/regions/{region}")
                        .access((who, m) -> new AuthorizationDecision(
                                member(who.get().getName(),
                                        m.getVariables().get("region"))))
                    .anyMessage().denyAll()                         // 방에 직접 보내기도
                    .build();
        }
        // #endregion
        static boolean member(String who, String region) { return MEMBERS.contains(who + ":" + region); }
        static AuthorizationManager<Message<?>> loose() { return MessageMatcherDelegatingAuthorizationManager.builder().simpSubscribeDestMatchers("/topic/regions/{region}").access((who, m) -> new AuthorizationDecision(MEMBERS.contains(who.get().getName() + ":" + m.getVariables().get("region")))).anyMessage().authenticated().build(); }
        @Override public void configureClientInboundChannel(ChannelRegistration r) { r.interceptors(new SecurityContextChannelInterceptor(), new AuthorizationChannelInterceptor(guard ? rules() : loose())); }

        // #region outbound
        /** 나가는 메시지마다 다시 봐요. 안 되면 버리고 구독도 지워요. */
        @Override public void configureClientOutboundChannel(ChannelRegistration r) {
            if (guard) r.interceptors(new ChannelInterceptor() {
                @Override public Message<?> preSend(Message<?> m, MessageChannel c) {
                    var h = m.getHeaders();
                    var type = SimpMessageHeaderAccessor.getMessageType(h);
                    if (type != SimpMessageType.MESSAGE) return m;
                    String id = SimpMessageHeaderAccessor.getSessionId(h);
                    String region = SimpMessageHeaderAccessor.getDestination(h)
                            .substring("/topic/regions/".length());
                    Line line = lines.open.get(id);
                    if (line == null || !line.ok(Instant.now())) return null;
                    if (member(line.who(), region)) return m;
                    unsubscribe(id, SimpMessageHeaderAccessor.getSubscriptionId(h));
                    return null;                                     // 이 사람에게만 안 가요
                }
            });
        }
        // #endregion
        void unsubscribe(String session, String subscription) {
            var a = SimpMessageHeaderAccessor.create(SimpMessageType.UNSUBSCRIBE); a.setSessionId(session); a.setSubscriptionId(subscription);
            channels.stream().filter(x -> "brokerChannel".equals(((AbstractMessageChannel) x).getBeanName())).findFirst().orElseThrow().send(MessageBuilder.createMessage(new byte[0], a.getMessageHeaders()));
        }
    }

    /** 이용자의 기기 하나. */
    static final class Phone extends StompSessionHandlerAdapter {
        final Map<String, List<String>> got = new ConcurrentHashMap<>(); volatile StompSession session; volatile int closed = -1; volatile boolean error; volatile long closedAt; String status = "";
        Phone(String token, String... origin) {
            var ws = new StandardWebSocketClient(); var c = new WebSocketStompClient(new WebSocketHandlerDecoratorOf(ws)); c.setMessageConverter(new StringMessageConverter());
            var h = new WebSocketHttpHeaders(); if (token != null) h.setBearerAuth(token); if (origin.length > 0) h.setOrigin(origin[0]);
            try { session = c.connectAsync(server.url("/live").replace("http", "ws"), h, this).get(3, TimeUnit.SECONDS); status = "연결됨"; }
            catch (ExecutionException e) { var m = java.util.regex.Pattern.compile("\\[(\\d{3})]").matcher("" + e.getCause() + e.getCause().getCause()); status = m.find() ? m.group(1) : "" + e.getCause(); }
            catch (Exception e) { status = "" + e; }
        }
        /** 연결이 닫힌 번호를 적어 둬요. */
        final class WebSocketHandlerDecoratorOf implements org.springframework.web.socket.client.WebSocketClient {
            final StandardWebSocketClient real; WebSocketHandlerDecoratorOf(StandardWebSocketClient r) { real = r; }
            WebSocketHandler wrap(WebSocketHandler h) { return new WebSocketHandlerDecorator(h) { @Override public void afterConnectionClosed(WebSocketSession s, CloseStatus c) throws Exception { closed = c.getCode(); closedAt = System.nanoTime(); super.afterConnectionClosed(s, c); } }; }
            public CompletableFuture<WebSocketSession> execute(WebSocketHandler h, String u, Object... v) { return real.execute(wrap(h), u, v); }
            public CompletableFuture<WebSocketSession> execute(WebSocketHandler h, WebSocketHttpHeaders x, java.net.URI u) { return real.execute(wrap(h), x, u); }
        }
        @Override public Type getPayloadType(StompHeaders h) { return String.class; }
        @Override public void handleFrame(StompHeaders h, Object body) { if (h.getDestination() == null) error = true; else got.computeIfAbsent(h.getDestination(), k -> new CopyOnWriteArrayList<>()).add((String) body); }
        @Override public void handleTransportError(StompSession s, Throwable e) { }
        void subscribe(String region) { session.subscribe("/topic/regions/" + region, this); nap(150); }
        int count(String region) { return got.getOrDefault("/topic/regions/" + region, List.of()).size(); }
        boolean open() { return session != null && session.isConnected(); }
    }
    static Web.Server server;
    static void say(String region) { server.get(SimpMessagingTemplate.class).convertAndSend("/topic/regions/" + region, "B17 돌아옴"); nap(150); }
    static String token(String who, String device, int seconds) { return Mint.token(server.get(JwtEncoder.class), s -> { s.sub = who; s.until = seconds; s.more = c -> c.claim("device", device); }); }
    static String heard(Phone p, String region) { int before = p.count(region); say(region); return p.count(region) > before ? "받음" : "안 옴"; }
    static boolean soon(int ms, BooleanSupplier done) { long end = System.nanoTime() + ms * 1_000_000L; while (System.nanoTime() < end) { if (done.getAsBoolean()) return true; nap(5); } return done.getAsBoolean(); }
    static void with(boolean on, Runnable job) { guard = on; MEMBERS.clear(); OUT.clear(); MEMBERS.addAll(List.of("u1:A", "u2:B")); server = Web.start(App.class); try { job.run(); } finally { server.get(Lines.class).clock.shutdownNow(); server.close(); } }
    static final int[] W = {44, 14};

    static void i01() {
        row(W, "u1은 A 소속, u2는 B 소속", "결과");
        with(true, () -> {
            var u1 = new Phone(token("u1", "phone", 60)); var u2 = new Phone(token("u2", "phone2", 60)); u1.subscribe("A"); u2.subscribe("B"); row(W, "u1이 A를 구독, A 소식", heard(u1, "A")); row(W, "B 소식이 u1에게", heard(u1, "B"));
            u1.subscribe("B"); soon(500, () -> !u1.open()); row(W, "u1이 B를 구독", u1.error ? "거절" : "?"); row(W, "거절된 뒤 u1의 연결", u1.open() ? "살아 있음" : "끊김"); row(W, "그동안 u2는 B 소식을", heard(u2, "B"));
            var u3 = new Phone(token("u1", "phone3", 60)); int before = u2.count("B"); u3.session.send("/topic/regions/B", "가짜 소식"); nap(200); row(W, "u1이 B 방에 직접 보냄", u2.count("B") > before ? "u2에게 감" : "안 감");
        });
    }
    static void i02() {
        row(W, "u1이 A를 구독한 뒤", "A 소식");
        with(true, () -> { var p = new Phone(token("u1", "phone", 60)); p.subscribe("A"); row(W, "소속일 때", heard(p, "A")); MEMBERS.remove("u1:A"); row(W, "소속에서 뺀 뒤", heard(p, "A")); MEMBERS.add("u1:A"); row(W, "다시 넣은 뒤, 구독은 안 함", heard(p, "A")); p.subscribe("A"); row(W, "다시 구독한 뒤", heard(p, "A")); row(W, "연결", p.open() ? "처음부터 그대로" : "끊김"); });
    }
    static void i03() {
        int[] w = {30, 10, 10, 10}; Instant zero = Instant.EPOCH; var line = new Line(null, "u1", "phone", zero.plusSeconds(60)); row(w, "60초짜리 연결", "59초", "60초", "61초"); row(w, "보내도 되는가", line.ok(zero.plusSeconds(59)) ? "예" : "아니요", line.ok(zero.plusSeconds(60)) ? "예" : "아니요", line.ok(zero.plusSeconds(61)) ? "예" : "아니요");
        with(true, () -> { var p = new Phone(token("u1", "phone", 2)); p.subscribe("A"); kit.Kit.say(""); row(W, "진짜 연결, 2초짜리 토큰", "결과"); row(W, "기한 전 A 소식", heard(p, "A")); soon(3000, () -> p.closed > 0); row(W, "기한이 되자 닫힌 번호", p.closed); row(W, "그 뒤 A 소식", heard(p, "A")); row(W, "다시 저절로 열렸나요", p.open() ? "예" : "아니요"); });
    }
    static void i04() {
        int[] w = {30, 14, 14}; row(w, "A 소식", "전화기", "태블릿");
        with(true, () -> { var p = new Phone(token("u1", "phone", 60)); var t = new Phone(token("u1", "tablet", 60)); p.subscribe("A"); t.subscribe("A"); say("A"); row(w, "로그아웃 전", p.count("A") == 1 ? "받음" : "안 옴", t.count("A") == 1 ? "받음" : "안 옴"); server.get(Lines.class).logout("phone"); soon(1000, () -> p.closed > 0); say("A"); row(w, "전화기만 로그아웃", "닫힘 " + p.closed, t.count("A") == 2 ? "받음" : "안 옴"); });
    }
    static void i05() {
        int[] w = {40, 14}; row(w, "모든 기기 로그아웃", "결과");
        with(true, () -> { var p = new Phone(token("u1", "phone", 60)); var t = new Phone(token("u1", "tablet", 60)); p.subscribe("A"); t.subscribe("A"); OUT.addAll(List.of("phone", "tablet")); row(w, "연결을 닫기 전, 전화기의 A 소식", heard(p, "A")); row(w, "연결을 닫기 전, 태블릿의 A 소식", heard(t, "A")); row(w, "그때 두 연결", p.open() && t.open() ? "아직 열림" : "닫힘"); for (String d : List.of("phone", "tablet")) server.get(Lines.class).logout(d); boolean both = soon(1000, () -> p.closed > 0 && t.closed > 0); row(w, "닫은 뒤 두 연결", both ? "닫힘 " + p.closed : "열림"); });
    }
    static void i06() {
        row(W, "연결의 한살이", "결과");
        with(true, () -> {
            row(W, "토큰 없이 연결", new Phone(null).status); row(W, "다른 사이트의 화면이 연결(Origin)", new Phone(token("u1", "phone", 60), "https://news.other.test").status);
            String two = token("u1", "phone", 2); var p = new Phone(two); row(W, "토큰을 들고 연결", p.status); p.subscribe("A"); row(W, "A 구독 뒤 소식", heard(p, "A")); row(W, "서버의 연결 장부", server.get(Lines.class).open.size() + "줄"); soon(3000, () -> p.closed > 0); nap(100); row(W, "기한이 되면", "닫힘 " + p.closed); row(W, "서버의 연결 장부", server.get(Lines.class).open.size() + "줄");
            kit.Kit.say(""); row(W, "닫힌 뒤 다시 연결", "결과"); row(W, "끝난 토큰으로 다시 연결", late(two)); var q = new Phone(token("u1", "phone", 60)); row(W, "새 토큰으로 다시 연결", q.status); row(W, "구독을 다시 안 하면", heard(q, "A")); q.subscribe("A"); row(W, "구독을 다시 하면", heard(q, "A"));
        });
    }
    static String late(String token) { var p = new Phone(token); soon(1000, () -> p.closed > 0); return p.closed > 0 ? "열리자마자 " + p.closed : p.status; }
    static void once() {
        int[] w = {40, 18, 14}; String[][] c = new String[5][2]; int k = 0;
        for (boolean on : new boolean[]{false, true}) { int i = k++; with(on, () -> {
            var p = new Phone(token("u1", "phone", 2)); var v = new Phone(token("u2", "phone2", 60)); p.subscribe("A"); v.subscribe("B"); c[0][i] = heard(p, "A"); int b = v.count("B"); var x = new Phone(token("u1", "x", 60)); x.session.send("/topic/regions/B", "가짜 소식"); nap(200); c[1][i] = v.count("B") > b ? "u2가 받음" : "안 감";
            MEMBERS.remove("u1:A"); c[2][i] = heard(p, "A"); MEMBERS.add("u1:A"); p.closed = p.closed; if (on && p.open()) p.subscribe("A"); nap(1500); c[3][i] = heard(p, "A"); c[4][i] = p.open() ? "열림" : "닫힘 " + p.closed;
        }); }
        String[] n = {"구독한 뒤 A 소식", "u1이 B 방에 직접 보낸 가짜 소식", "A 소속에서 뺀 뒤 A 소식", "토큰의 기한이 지난 뒤 A 소식", "그때 연결"}; row(w, "u1의 연결", "접속할 때만 확인", "넷 다 확인"); for (int i = 0; i < 5; i++) row(w, n[i], c[i][0], c[i][1]);
    }
    public static void main(String[] args) {
        switch (args.length == 0 ? "" : args[0]) { case "I01" -> i01(); case "I02" -> i02(); case "I03" -> i03(); case "I04" -> i04(); case "I05" -> i05(); case "I06" -> i06(); default -> once(); }
        System.exit(0);
    }
}

package lab;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.*;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 번호를 매기는 채팅(/chat)과, 쉬지 않고 보내는 서버(/feed) */
@SpringBootApplication @EnableWebSocket @RestController
public class App implements WebSocketConfigurer {
    static final JsonMapper json = new JsonMapper();
    static String ask(WebSocketSession s, String key, String other) { String v = UriComponentsBuilder.fromUri(s.getUri()).build().getQueryParams().getFirst(key); return v == null ? other : v; }
    final Chat chat; final Feed feed;
    /** --cut=10,25: 그 번호의 글을 저장한 다음, 답하기 전에 모두의 연결을 끊어요.  --same=false: 같은 글이 또 와도 알아보지 않아요 */
    App(@Value("${cut:}") Set<Integer> cut, @Value("${same:true}") boolean same, @Value("${way:turn}") String way, @Value("${rate:1000}") int rate, @Value("${size:4000}") int size, @Value("${room:500}") int room) {
        chat = new Chat(cut, same); feed = new Feed(way, rate, size, room); }
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry r) { r.addHandler(chat, "/chat").addHandler(feed, "/feed").setAllowedOrigins("*"); }   // 실습용
    @GetMapping("/hello") String hello() { return "안녕\n"; }
    @GetMapping("/saved") String saved() { synchronized (chat) { return "저장된 글 " + chat.log.size() + "개, 겹친 글 " + (chat.log.size() - new HashSet<>(chat.texts).size()) + "개\n"; } }
    @GetMapping("/feed-state") String state() { return feed.state(); }
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    static class Chat extends TextWebSocketHandler {
        final Set<Integer> cut; final boolean same; final List<String> log = new ArrayList<>(), texts = new ArrayList<>();
        final Map<String, Integer> seen = new HashMap<>(); final Set<WebSocketSession> guests = new HashSet<>();
        Chat(Set<Integer> cut, boolean same) { this.cut = cut; this.same = same; }

        @Override public synchronized void afterConnectionEstablished(WebSocketSession me) throws Exception {
            String after = ask(me, "after", null);
            if (after != null) catchUp(me, Integer.parseInt(after));                  // 못 본 것을 먼저 주고
            guests.add(me);                                                           // 그다음부터 새 글을 줘요
        }
        void catchUp(WebSocketSession me, int after) throws Exception { for (String m : List.copyOf(log.subList(after, log.size()))) me.sendMessage(new TextMessage(m)); }

        @Override protected synchronized void handleTextMessage(WebSocketSession me, TextMessage message) throws Exception {
            JsonNode in = json.readTree(message.getPayload());
            if (in.has("after")) { catchUp(me, in.get("after").asInt()); return; }
            String id = in.path("id").asString(null), text = in.get("text").asString();
            Integer no = id == null || !same ? null : seen.get(id);                          // 실제 서비스라면 DB의 유니크 키
            if (no == null) {
                no = log.size() + 1; if (id != null) seen.put(id, no);
                String out = json.writeValueAsString(Map.of("no", no, "text", text)); log.add(out); texts.add(text);
                if (cut.contains(no)) { for (var g : List.copyOf(guests)) g.close(CloseStatus.SERVICE_RESTARTED); guests.clear(); return; }
                for (var g : guests) try { g.sendMessage(new TextMessage(out)); } catch (Exception gone) { }
            }
            if (id != null) me.sendMessage(new TextMessage(json.writeValueAsString(Map.of("ok", id))));
        }
        @Override public synchronized void afterConnectionClosed(WebSocketSession me, CloseStatus s) { guests.remove(me); }
    }

    /** 1초에 rate번, size바이트짜리 새 값을 모두에게 보내요. 보내는 방법(way)이 저마다 달라요 */
    static class Feed extends TextWebSocketHandler {
        final String way; final int room; final Map<String, Guest> guests = new ConcurrentHashMap<>(); volatile long made;
        class Guest {
            final WebSocketSession line; final String name;
            final BlockingQueue<TextMessage> waiting = way.equals("endless") ? new LinkedBlockingQueue<>() : new ArrayBlockingQueue<>(room);
            final AtomicReference<TextMessage> latest = new AtomicReference<>(); final Semaphore fresh = new Semaphore(0), ready = new Semaphore(1);
            Guest(WebSocketSession raw, String name) {
                line = way.equals("deco") ? new ConcurrentWebSocketSessionDecorator(raw, 5000, 64 * 1024) : raw; this.name = name;
                if (Set.of("close", "endless", "drop").contains(way)) Thread.ofVirtual().start(() -> { try { while (true) write(waiting.take()); } catch (Exception gone) { } });
                if (Set.of("latest", "ack").contains(way)) Thread.ofVirtual().start(() -> { try { while (true) {
                    if (way.equals("ack")) ready.acquire();                           // 앞의 것을 받았다는 답이 와야 다음 것을 보내요
                    fresh.acquire(); fresh.drainPermits(); write(latest.getAndSet(null)); } } catch (Exception gone) { } });
            }
            void write(TextMessage m) throws Exception { if (m != null) line.sendMessage(m); }
            void give(TextMessage m) throws Exception {
                switch (way) {
                    case "turn", "deco" -> write(m);                                  // 보내는 스레드 하나가 차례로
                    case "latest", "ack" -> { latest.set(m); fresh.release(); }       // 자리가 하나뿐이라 옛 값은 덮여요
                    case "drop" -> { while (!waiting.offer(m)) waiting.poll(); }      // 꽉 차면 오래된 것을 버려요
                    default -> { if (!waiting.offer(m)) throw new IllegalStateException("줄이 꽉 찼어요"); }
                }
            }
        }
        Feed(String way, int rate, int size, int room) {
            this.way = way; this.room = room; String fill = "x".repeat(Math.max(0, size - 30));
            Thread.ofPlatform().daemon().start(() -> { long next = System.nanoTime();
                while (true) {
                    if (!guests.isEmpty()) { var m = new TextMessage(++made + " " + System.currentTimeMillis() + " " + fill); for (var g : guests.values()) try { g.give(m); } catch (Exception e) { away(g, e); } }
                    else next = System.nanoTime();
                    next += 1_000_000_000L / rate; long rest = next - System.nanoTime(); if (rest > 0) LockSupport.parkNanos(rest);
                } });
        }
        /** 못 따라오는 손님을 내보내요. 닫는 일도 막힐 수 있어 다른 스레드가 해요 */
        void away(Guest g, Exception why) {
            guests.remove(g.name); System.out.println("내보냄 " + g.name + ": " + why);
            Thread.ofVirtual().start(() -> { try { g.line.close(CloseStatus.SESSION_NOT_RELIABLE); } catch (Exception gone) { } });
        }
        @Override public void afterConnectionEstablished(WebSocketSession s) { String n = ask(s, "name", s.getId()); guests.put(n, new Guest(s, n)); }
        @Override protected void handleTextMessage(WebSocketSession s, TextMessage m) { var g = guests.get(ask(s, "name", s.getId())); if (g != null) g.ready.release(); }
        @Override public void afterConnectionClosed(WebSocketSession s, CloseStatus c) { guests.remove(ask(s, "name", s.getId())); }
        String state() { var sb = new StringBuilder("" + made); for (var g : guests.values()) sb.append(" ").append(g.name).append("=").append(g.waiting.size()); return sb + "\n"; }
    }
}

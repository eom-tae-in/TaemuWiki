import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import com.sun.net.httpserver.*;

/**
 * 22-07 WebSocket과 SSE — 실습 (같은 폴더의 MiniWsServer.java를 함께 써요)
 *   ① 서버가 알릴 일 5개를 네 방식으로: 짧은 폴링 / 긴 폴링 / SSE / WebSocket — 요청 수와 지연
 *   ② WebSocket 핸드셰이크: RFC 6455의 예시 키로 Accept 값 계산
 *   ③ JDK의 WebSocket 클라이언트 ↔ 미니 WebSocket 서버: 서버가 먼저 보내기, 마스크, 조각난 메시지, ping/pong, close
 *   ④ Listener.request(n)를 잊으면: 메시지가 멈춰요
 *   ⑤ SSE: 이벤트 형식, 끊긴 뒤 Last-Event-ID로 이어 받기
 * 실행: java -Dstdout.encoding=UTF-8 PushLab.java
 */
public class PushLab {
    record Event(int id, long nanos, String data) {}
    static final List<Event> EVENTS = new CopyOnWriteArrayList<>();
    static final Object LOCK = new Object();
    static final Map<String, AtomicInteger> REQUESTS = new ConcurrentHashMap<>();

    public static void main(String[] args) throws Exception {
        compare();
        handshake();
        websocket();
        forgetRequest();
        sse();
    }

    // ① ------------------------------------------------------------------
    static void compare() throws Exception {
        System.out.println("① 서버가 알릴 일 5개(300ms부터 200ms 간격)를 받는 네 방식");
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        srv.createContext("/poll", ex -> { count("짧은 폴링"); int after = after(ex); reply(ex, after(after)); });
        srv.createContext("/long", ex -> {
            count("긴 폴링");
            int after = after(ex);
            long deadline = System.nanoTime() + 5_000_000_000L;
            synchronized (LOCK) { while (after(after).isEmpty() && System.nanoTime() < deadline) { try { LOCK.wait(100); } catch (InterruptedException e) { return; } } }
            reply(ex, after(after));
        });
        srv.createContext("/sse", ex -> {
            count("SSE");
            ex.getResponseHeaders().add("Content-Type", "text/event-stream");
            ex.sendResponseHeaders(200, 0);
            try (OutputStream o = ex.getResponseBody()) {
                o.flush();                                                   // 헤더를 바로 내보냄(안 하면 첫 이벤트까지 붙잡혀요)
                int sent = 0;
                while (sent < 5) {
                    synchronized (LOCK) { while (EVENTS.size() <= sent) { try { LOCK.wait(100); } catch (InterruptedException e) { return; } } }
                    Event e = EVENTS.get(sent++);
                    o.write(("id: " + e.id() + "\ndata: " + e.nanos() + "\n\n").getBytes(StandardCharsets.UTF_8));
                    o.flush();
                }
            }
        });
        srv.start();
        String base = "http://127.0.0.1:" + srv.getAddress().getPort();
        try (HttpClient client = HttpClient.newHttpClient()) {
            for (String mode : List.of("짧은 폴링", "긴 폴링", "SSE", "WebSocket")) {
                EVENTS.clear();
                REQUESTS.clear();
                List<Double> delays = Collections.synchronizedList(new ArrayList<>());
                CountDownLatch ready = new CountDownLatch(1);                         // 연결이 준비된 뒤부터 시계를 돌려요
                Thread producer = Thread.ofPlatform().start(() -> {
                    try { ready.await(); } catch (InterruptedException e) { return; }
                    sleep(300);
                    for (int i = 1; i <= 5; i++) {
                        synchronized (LOCK) { EVENTS.add(new Event(i, System.nanoTime(), "주문 " + i)); LOCK.notifyAll(); }
                        if (i < 5) sleep(200);
                    }
                });
                switch (mode) {
                    case "짧은 폴링" -> {
                        ready.countDown();
                        int last = 0;
                        while (last < 5) {
                            String body = client.send(HttpRequest.newBuilder(URI.create(base + "/poll?after=" + last)).build(), HttpResponse.BodyHandlers.ofString()).body();
                            last = consume(body, last, delays);
                            if (last < 5) sleep(500);
                        }
                    }
                    case "긴 폴링" -> {
                        ready.countDown();
                        int last = 0;
                        while (last < 5) last = consume(client.send(HttpRequest.newBuilder(URI.create(base + "/long?after=" + last)).build(), HttpResponse.BodyHandlers.ofString()).body(), last, delays);
                    }
                    case "SSE" -> {
                        HttpResponse<java.util.stream.Stream<String>> r = client.send(HttpRequest.newBuilder(URI.create(base + "/sse")).build(), HttpResponse.BodyHandlers.ofLines());
                        ready.countDown();
                        r.body().filter(l -> l.startsWith("data: ")).forEach(l -> delays.add((System.nanoTime() - Long.parseLong(l.substring(6))) / 1e6));
                    }
                    case "WebSocket" -> {
                        try (MiniPushWs ws = new MiniPushWs()) {
                            REQUESTS.computeIfAbsent("WebSocket", k -> new AtomicInteger()).incrementAndGet();
                            CountDownLatch got = new CountDownLatch(5);
                            WebSocket w = client.newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + ws.port() + "/"), new WebSocket.Listener() {
                                public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                                    delays.add((System.nanoTime() - Long.parseLong(data.toString())) / 1e6);
                                    got.countDown();
                                    webSocket.request(1);
                                    return null;
                                }
                            }).join();
                            ready.countDown();
                            got.await();
                            w.sendClose(WebSocket.NORMAL_CLOSURE, "").join();
                        }
                    }
                }
                producer.join();
                double avg = delays.stream().mapToDouble(d -> d).average().orElse(-1), max = delays.stream().mapToDouble(d -> d).max().orElse(-1);
                System.out.printf("  %-10s HTTP 요청·연결 %d번, 받은 이벤트 %d개, 지연 평균 %6.1f ms · 최대 %6.1f ms%n", mode, REQUESTS.getOrDefault(mode, new AtomicInteger()).get(), delays.size(), avg, max);
            }
        } finally {
            srv.stop(0);
        }
    }

    static void count(String k) { REQUESTS.computeIfAbsent(k, x -> new AtomicInteger()).incrementAndGet(); }
    static int after(HttpExchange ex) { return Integer.parseInt(ex.getRequestURI().getQuery().split("=")[1]); }
    static List<Event> after(int id) { List<Event> r = new ArrayList<>(); for (Event e : EVENTS) if (e.id() > id) r.add(e); return r; }
    static void reply(HttpExchange ex, List<Event> es) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Event e : es) sb.append(e.id()).append(':').append(e.nanos()).append('\n');
        byte[] b = sb.toString().getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(200, b.length == 0 ? -1 : b.length);
        if (b.length > 0) ex.getResponseBody().write(b);
        ex.close();
    }
    static int consume(String body, int last, List<Double> delays) {
        for (String l : body.split("\n")) {
            if (l.isBlank()) continue;
            String[] f = l.split(":");
            delays.add((System.nanoTime() - Long.parseLong(f[1])) / 1e6);
            last = Integer.parseInt(f[0]);
        }
        return last;
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** ①의 WebSocket용: 연결되면 이벤트가 생길 때마다 서버가 먼저 보내요. */
    static class MiniPushWs implements AutoCloseable {
        final ServerSocket ss = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        MiniPushWs() throws IOException {
            Thread.ofPlatform().daemon().start(() -> {
                try (Socket s = ss.accept()) {
                    DataInputStream in = new DataInputStream(s.getInputStream());
                    String line, key = null;
                    while (!(line = MiniWsServer.readLine(in)).isEmpty()) if (line.toLowerCase().startsWith("sec-websocket-key:")) key = line.substring(18).trim();
                    s.getOutputStream().write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + MiniWsServer.accept(key) + "\r\n\r\n").getBytes());
                    for (int sent = 0; sent < 5; ) {
                        synchronized (LOCK) { while (EVENTS.size() <= sent) LOCK.wait(100); }
                        MiniWsServer.send(s.getOutputStream(), 1, String.valueOf(EVENTS.get(sent++).nanos()).getBytes());
                    }
                    in.readNBytes(2);                                    // 클라이언트의 close를 기다렸다가
                } catch (Exception e) { }
            });
        }
        int port() { return ss.getLocalPort(); }
        public void close() throws IOException { ss.close(); }
    }

    // ② ------------------------------------------------------------------
    static void handshake() throws Exception {
        System.out.println("\n② WebSocket 핸드셰이크 — RFC 6455 본문의 예시 키");
        String key = "dGhlIHNhbXBsZSBub25jZQ==";
        System.out.println("  Sec-WebSocket-Key: " + key + "  (\"" + new String(Base64.getDecoder().decode(key), StandardCharsets.US_ASCII) + "\"의 base64)");
        System.out.println("  Sec-WebSocket-Accept = base64(SHA-1(키 + \"" + MiniWsServer.GUID + "\")) = " + MiniWsServer.accept(key));
    }

    // ③ ------------------------------------------------------------------
    static void websocket() throws Exception {
        System.out.println("\n③ JDK WebSocket 클라이언트 ↔ 미니 WebSocket 서버");
        List<String> client = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch closed = new CountDownLatch(1);
        try (MiniWsServer server = new MiniWsServer(); HttpClient http = HttpClient.newHttpClient()) {
            WebSocket ws = http.newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + server.port() + "/chat"), new WebSocket.Listener() {
                public void onOpen(WebSocket w) { client.add("  [클라] onOpen"); w.request(1); }
                public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) { client.add("  [클라] onText \"" + data + "\""); w.request(1); return null; }
                public CompletionStage<?> onPong(WebSocket w, java.nio.ByteBuffer message) { client.add("  [클라] onPong \"" + StandardCharsets.UTF_8.decode(message) + "\""); w.request(1); return null; }
                public CompletionStage<?> onClose(WebSocket w, int code, String reason) { client.add("  [클라] onClose " + code + " \"" + reason + "\""); closed.countDown(); return null; }
            }).join();
            ws.sendText("hello", true).join();
            ws.sendText("frag-", false).join();                         // 메시지 하나를 두 프레임으로
            ws.sendText("ment", true).join();
            ws.sendPing(java.nio.ByteBuffer.wrap("살아 있니".getBytes(StandardCharsets.UTF_8))).join();
            Thread.sleep(200);
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
            closed.await(2, TimeUnit.SECONDS);
            Thread.sleep(100);
            System.out.println("  서버 쪽 기록:");
            server.log.forEach(System.out::println);
            System.out.println("  클라이언트 쪽 기록:");
            client.forEach(System.out::println);
        }
    }

    // ④ ------------------------------------------------------------------
    static void forgetRequest() throws Exception {
        System.out.println("\n④ Listener에서 request(1)을 다시 부르지 않으면");
        try (MiniWsServer server = new MiniWsServer(); HttpClient http = HttpClient.newHttpClient()) {
            List<String> got = Collections.synchronizedList(new ArrayList<>());
            WebSocket ws = http.newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + server.port() + "/"), new WebSocket.Listener() {
                public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) { got.add(data.toString()); return null; }   // request(1) 없음
            }).join();
            for (int i = 1; i <= 3; i++) ws.sendText("m" + i, true).join();
            Thread.sleep(300);
            System.out.println("  서버는 4개를 보냈는데(공지 1 + 에코 3) 받은 것 " + got.size() + "개: " + got);
            ws.request(10);
            Thread.sleep(200);
            System.out.println("  request(10) 뒤 → " + got.size() + "개: " + got);
            ws.abort();
        }
    }

    // ⑤ ------------------------------------------------------------------
    static void sse() throws Exception {
        System.out.println("\n⑤ SSE — 이벤트 형식과 Last-Event-ID로 이어 받기");
        AtomicInteger connections = new AtomicInteger();
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        srv.createContext("/orders", ex -> {
            int n = connections.incrementAndGet();
            String lastId = ex.getRequestHeaders().getFirst("Last-Event-ID");
            System.out.println("  [서버] 연결 #" + n + ", Accept=" + ex.getRequestHeaders().getFirst("Accept") + ", Last-Event-ID=" + lastId);
            ex.getResponseHeaders().add("Content-Type", "text/event-stream; charset=utf-8");
            ex.getResponseHeaders().add("Cache-Control", "no-cache");
            ex.sendResponseHeaders(200, 0);
            try (OutputStream o = ex.getResponseBody()) {
                int start = lastId == null ? 1 : Integer.parseInt(lastId) + 1;
                if (lastId == null) o.write("retry: 300\n: 주석은 콜론으로 시작해요 — 연결 유지용으로도 써요\n\n".getBytes(StandardCharsets.UTF_8));
                int end = lastId == null ? 3 : 5;                        // 첫 연결은 3번까지 보내고 끊김(장애 흉내)
                for (int id = start; id <= end; id++) {
                    String ev = id == 5 ? "event: done\nid: 5\ndata: 끝\n\n" : "event: order\nid: " + id + "\ndata: {\"no\":" + id + ",\n data: \"item\":\"책\"}\n\n";
                    o.write(ev.replace("\n data: ", "\ndata: ").getBytes(StandardCharsets.UTF_8));
                    o.flush();
                    sleep(50);
                }
            }
        });
        srv.start();
        URI uri = URI.create("http://127.0.0.1:" + srv.getAddress().getPort() + "/orders");
        try (HttpClient client = HttpClient.newHttpClient()) {
            String lastId = null;
            long retry = 3000;
            boolean done = false;
            List<String> rawShown = new ArrayList<>();
            while (!done) {
                HttpRequest.Builder b = HttpRequest.newBuilder(uri).header("Accept", "text/event-stream");
                if (lastId != null) b.header("Last-Event-ID", lastId);
                HttpResponse<java.util.stream.Stream<String>> r = client.send(b.build(), HttpResponse.BodyHandlers.ofLines());
                String event = "message", id = null;
                StringBuilder data = new StringBuilder();
                for (Iterator<String> it = r.body().iterator(); it.hasNext(); ) {
                    String line = it.next();
                    if (rawShown.size() < 9) rawShown.add(line);
                    if (line.isEmpty()) {                                    // 빈 줄 = 이벤트 하나 끝
                        if (data.length() > 0) {
                            System.out.println("  [클라] 이벤트 " + event + " id=" + id + " data=" + data.toString().replace("\n", "⏎"));
                            if (id != null) lastId = id;
                            if (event.equals("done")) done = true;
                        }
                        event = "message"; id = null; data.setLength(0);
                    } else if (line.startsWith(":")) {
                    } else if (line.startsWith("retry: ")) retry = Long.parseLong(line.substring(7));
                    else if (line.startsWith("event: ")) event = line.substring(7);
                    else if (line.startsWith("id: ")) id = line.substring(4);
                    else if (line.startsWith("data: ")) { if (data.length() > 0) data.append('\n'); data.append(line.substring(6)); }
                }
                if (!done) { System.out.println("  [클라] 연결이 끊김 → " + retry + "ms 뒤 Last-Event-ID=" + lastId + "로 다시 연결"); sleep(retry); }
            }
            System.out.println("  첫 연결에서 받은 날것의 줄(앞부분):");
            for (String l : rawShown) System.out.println("    |" + l);
        } finally {
            srv.stop(0);
        }
    }
}

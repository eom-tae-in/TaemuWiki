import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.KeyStore;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import com.sun.net.httpserver.*;

/**
 * 22-05 HttpClient — 실습 (같은 폴더의 H2Mini.java를 함께 써요. JDK 22+ 여러 파일 소스 실행)
 *   ① HttpURLConnection의 옛 함정   ② HttpClient 기본: 상태 코드는 예외가 아님, 리다이렉트 기본값 NEVER
 *   ③ HttpClient가 실제로 보내는 바이트(HTTP/1.1, http://의 h2c 업그레이드 시도)   ④ 연결 재사용과 동시 요청
 *   ⑤ HTTP/2: TLS + ALPN, 프레임, 한 연결 위의 여러 스트림, HPACK   ⑥ 시간 제한 세 가지   ⑦ 비동기와 가상 스레드
 * 실행: java -Dstdout.encoding=UTF-8 HttpLab.java   (⑤는 keytool로 work/에 임시 인증서를 만들고 끝나면 지워요)
 */
public class HttpLab {
    static final InetAddress LO;
    static { try { LO = InetAddress.getByName("127.0.0.1"); } catch (UnknownHostException e) { throw new ExceptionInInitializerError(e); } }
    static final Set<Integer> PORTS = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) throws Exception {
        HttpServer srv = server();
        String base = "http://127.0.0.1:" + srv.getAddress().getPort();
        try {
            legacy(base);
            basics(base);
            wire();
            reuse(base);
            http2();
            timeouts(base);
            async(base);
        } finally {
            srv.stop(0);
        }
    }

    /** jdk.httpserver(HTTP/1.1 전용) — 요청마다 가상 스레드, 상대 포트를 모아 연결 수를 세요. */
    static HttpServer server() throws IOException {
        HttpServer s = HttpServer.create(new InetSocketAddress(LO, 0), 0);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/hello", ex -> reply(ex, 200, "안녕"));
        s.createContext("/missing", ex -> reply(ex, 404, "{\"error\":\"없어요\"}"));
        s.createContext("/old", ex -> { ex.getResponseHeaders().add("Location", "/hello"); reply(ex, 302, ""); });
        s.createContext("/slow", ex -> { sleep(200); reply(ex, 200, "느림"); });
        s.createContext("/late-headers", ex -> { sleep(2000); reply(ex, 200, "늦은 헤더"); });
        s.createContext("/late-body", ex -> {
            ex.sendResponseHeaders(200, 0);                                       // 0 = chunked: 헤더는 바로
            try (OutputStream o = ex.getResponseBody()) { o.write("앞부분 ".getBytes(StandardCharsets.UTF_8)); o.flush(); sleep(1500); o.write("뒷부분".getBytes(StandardCharsets.UTF_8)); }
        });
        s.start();
        return s;
    }

    static void reply(HttpExchange ex, int code, String body) throws IOException {
        PORTS.add(ex.getRemoteAddress().getPort());
        ex.getRequestBody().readAllBytes();
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
        ex.sendResponseHeaders(code, b.length == 0 ? -1 : b.length);
        if (b.length > 0) ex.getResponseBody().write(b);
        ex.close();
    }

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    // ① ------------------------------------------------------------------
    static void legacy(String base) throws Exception {
        System.out.println("① HttpURLConnection(1997)의 옛 함정");
        HttpURLConnection c = (HttpURLConnection) URI.create(base + "/hello").toURL().openConnection();
        System.out.println("  기본 시간 제한: connectTimeout=" + c.getConnectTimeout() + ", readTimeout=" + c.getReadTimeout() + "  (0 = 무한)");
        c.disconnect();
        HttpURLConnection m = (HttpURLConnection) URI.create(base + "/missing").toURL().openConnection();
        try { m.getInputStream(); }
        catch (FileNotFoundException e) {
            System.out.println("  404에 getInputStream() → FileNotFoundException: " + e.getMessage().replace(base, ""));
            System.out.println("    본문은 getErrorStream()에: " + new String(m.getErrorStream().readAllBytes(), StandardCharsets.UTF_8) + " (상태 " + m.getResponseCode() + ")");
        }
        for (boolean readBody : new boolean[] { true, false }) {
            PORTS.clear();
            for (int i = 0; i < 3; i++) {
                HttpURLConnection h = (HttpURLConnection) URI.create(base + "/hello").toURL().openConnection();
                h.getResponseCode();
                if (readBody) try (InputStream in = h.getInputStream()) { in.readAllBytes(); }
            }
            System.out.println("  요청 3번, 본문을 " + (readBody ? "끝까지 읽고 close" : "안 읽음        ") + " → 서버가 본 연결 " + PORTS.size() + "개");
        }
    }

    // ② ------------------------------------------------------------------
    static void basics(String base) throws Exception {
        System.out.println("\n② HttpClient(JDK 11) 기본");
        try (HttpClient client = HttpClient.newHttpClient()) {
            System.out.println("  기본값: version=" + client.version() + ", followRedirects=" + client.followRedirects() + ", connectTimeout=" + client.connectTimeout());
            HttpResponse<String> r = client.send(HttpRequest.newBuilder(URI.create(base + "/hello")).build(), HttpResponse.BodyHandlers.ofString());
            System.out.println("  GET /hello → " + r.statusCode() + " " + r.version() + " \"" + r.body() + "\" content-type=" + r.headers().firstValue("content-type").orElse("-"));
            HttpResponse<String> nf = client.send(HttpRequest.newBuilder(URI.create(base + "/missing")).build(), HttpResponse.BodyHandlers.ofString());
            System.out.println("  GET /missing → 예외 없이 " + nf.statusCode() + " " + nf.body() + "  ← 상태 코드 확인은 내 몫");
            HttpResponse<String> red = client.send(HttpRequest.newBuilder(URI.create(base + "/old")).build(), HttpResponse.BodyHandlers.ofString());
            System.out.println("  GET /old (리다이렉트 NEVER) → " + red.statusCode() + " Location=" + red.headers().firstValue("location").orElse("-"));
        }
        try (HttpClient follow = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()) {
            HttpResponse<String> r = follow.send(HttpRequest.newBuilder(URI.create(base + "/old")).build(), HttpResponse.BodyHandlers.ofString());
            System.out.println("  GET /old (NORMAL) → " + r.statusCode() + " \"" + r.body() + "\" 최종 URI 경로 " + r.uri().getPath() + ", 이전 응답 " + r.previousResponse().map(p -> p.statusCode()).orElse(0));
        }
    }

    // ③ ------------------------------------------------------------------
    static void wire() throws Exception {
        System.out.println("\n③ HttpClient가 실제로 보내는 바이트");
        try (ServerSocket raw = new ServerSocket(0, 50, LO)) {
            Thread t = Thread.ofPlatform().start(() -> {
                for (int i = 0; i < 2; i++) {
                    try (Socket s = raw.accept()) {
                        BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1));
                        List<String> lines = new ArrayList<>();
                        String line;
                        while ((line = in.readLine()) != null && !line.isEmpty()) lines.add(line);
                        System.out.println("  [" + (i == 0 ? "기본(HTTP_2) 클라이언트가 http://로" : "version(HTTP_1_1)") + "] 받은 요청 헤더:");
                        for (String l : lines) System.out.println("    " + (l.startsWith("HTTP2-Settings") ? l.substring(0, 16) + " (설정 값 base64 생략)" : l.replaceAll("Java-http-client/\\S+", "Java-http-client/(JDK 버전)")));
                        s.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\nok".getBytes(StandardCharsets.US_ASCII));
                    } catch (IOException e) { throw new UncheckedIOException(e); }
                }
            });
            URI u = URI.create("http://127.0.0.1:" + raw.getLocalPort() + "/items?page=2");
            try (HttpClient h2 = HttpClient.newHttpClient()) {
                HttpResponse<String> r = h2.send(HttpRequest.newBuilder(u).build(), HttpResponse.BodyHandlers.ofString());
                System.out.println("    → 서버가 업그레이드를 무시하고 HTTP/1.1로 답하자 response.version() = " + r.version());
            }
            try (HttpClient h1 = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
                HttpResponse<String> r = h1.send(HttpRequest.newBuilder(u).build(), HttpResponse.BodyHandlers.ofString());
                System.out.println("    → response.version() = " + r.version());
            }
            t.join();
        }
    }

    // ④ ------------------------------------------------------------------
    static void reuse(String base) throws Exception {
        System.out.println("\n④ 연결 재사용 — 서버가 본 연결 수");
        try (HttpClient client = HttpClient.newHttpClient()) {
            PORTS.clear();
            for (int i = 0; i < 10; i++) client.send(HttpRequest.newBuilder(URI.create(base + "/hello")).build(), HttpResponse.BodyHandlers.discarding());
            System.out.println("  같은 클라이언트로 차례로 10번 → 연결 " + PORTS.size() + "개 (keep-alive, 유휴 30초 뒤 정리)");
            PORTS.clear();
            List<CompletableFuture<HttpResponse<Void>>> fs = new ArrayList<>();
            for (int i = 0; i < 10; i++) fs.add(client.sendAsync(HttpRequest.newBuilder(URI.create(base + "/slow")).build(), HttpResponse.BodyHandlers.discarding()));
            fs.forEach(CompletableFuture::join);
            System.out.println("  동시에 10번(HTTP/1.1 서버) → 연결 " + PORTS.size() + "개 — HTTP/1.1은 한 연결에 한 번에 요청 하나");
        }
        PORTS.clear();
        for (int i = 0; i < 5; i++) try (HttpClient c = HttpClient.newHttpClient()) { c.send(HttpRequest.newBuilder(URI.create(base + "/hello")).build(), HttpResponse.BodyHandlers.discarding()); }
        System.out.println("  요청마다 HttpClient를 새로 만들면 5번 → 연결 " + PORTS.size() + "개");
    }

    // ⑤ ------------------------------------------------------------------
    static void http2() throws Exception {
        System.out.println("\n⑤ HTTP/2 — TLS + ALPN, 한 연결 위의 여러 스트림");
        Path work = Path.of("work").toAbsolutePath();
        Files.createDirectories(work);
        Path ks = work.resolve("h2.p12");
        try {
            String keytool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString();
            ProcessBuilder pb = new ProcessBuilder(keytool, "-genkeypair", "-alias", "h2", "-keyalg", "EC", "-groupname", "secp256r1", "-validity", "2",
                    "-dname", "CN=localhost", "-ext", "SAN=dns:localhost,ip:127.0.0.1", "-keystore", ks.toString(), "-storetype", "PKCS12", "-storepass", "changeit")
                    .redirectErrorStream(true);
            pb.environment().remove("JAVA_TOOL_OPTIONS");
            Process p = pb.start();
            p.getInputStream().readAllBytes();
            if (p.waitFor() != 0) throw new IllegalStateException("keytool 실패");
            KeyStore store = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(ks)) { store.load(in, "changeit".toCharArray()); }
            KeyManagerFactory kmf = KeyManagerFactory.getInstance("PKIX");
            kmf.init(store, "changeit".toCharArray());
            TrustManagerFactory tmf = TrustManagerFactory.getInstance("PKIX");
            tmf.init(store);
            SSLContext serverCtx = SSLContext.getInstance("TLS"), clientCtx = SSLContext.getInstance("TLS");
            serverCtx.init(kmf.getKeyManagers(), null, null);
            clientCtx.init(null, tmf.getTrustManagers(), null);
            try (H2Mini h2 = new H2Mini(serverCtx); HttpClient client = HttpClient.newBuilder().sslContext(clientCtx).build()) {
                URI u = URI.create("https://localhost:" + h2.port() + "/items");
                HttpResponse<String> first = client.send(HttpRequest.newBuilder(u).build(), HttpResponse.BodyHandlers.ofString());
                List<CompletableFuture<HttpResponse<String>>> fs = new ArrayList<>();
                for (int i = 0; i < 3; i++) fs.add(client.sendAsync(HttpRequest.newBuilder(u).build(), HttpResponse.BodyHandlers.ofString()));   // 같은 주소 — HPACK 동적 표 효과
                List<String> bodies = new ArrayList<>();
                for (var f : fs) bodies.add(f.join().body());
                Thread.sleep(100);
                h2.log.forEach(System.out::println);
                System.out.println("  첫 응답: " + first.version() + " \"" + first.body() + "\", 이어서 동시 3개: " + bodies);
                System.out.println("  TCP 연결 수 = " + h2.connections.get());
            }
        } finally {
            Files.deleteIfExists(ks);
            Files.deleteIfExists(work);
        }
    }

    // ⑥ ------------------------------------------------------------------
    static void timeouts(String base) throws Exception {
        System.out.println("\n⑥ 시간 제한 세 가지");
        try (ServerSocket full = new ServerSocket(0, 1, LO)) {                // accept를 안 하는 서버 — 큐를 채워 둠
            List<Socket> fill = new ArrayList<>();
            for (int i = 0; i < 2; i++) { Socket s = new Socket(); s.connect(full.getLocalSocketAddress(), 500); fill.add(s); }
            try (HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300)).build()) {
                long t0 = System.nanoTime();
                try { c.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + full.getLocalPort() + "/")).build(), HttpResponse.BodyHandlers.ofString()); }
                catch (HttpConnectTimeoutException e) { System.out.printf("  connectTimeout 300ms, 연결이 안 맺어짐 → %s (%.0f ms)%n", e.getClass().getSimpleName(), (System.nanoTime() - t0) / 1e6); }
            }
            for (Socket s : fill) s.close();
        }
        try (HttpClient c = HttpClient.newHttpClient()) {
            long t0 = System.nanoTime();
            try { c.send(HttpRequest.newBuilder(URI.create(base + "/late-headers")).timeout(Duration.ofMillis(300)).build(), HttpResponse.BodyHandlers.ofString()); }
            catch (HttpTimeoutException e) { System.out.printf("  request.timeout 300ms, 헤더가 2초 뒤 → %s: %s (%.0f ms)%n", e.getClass().getSimpleName(), e.getMessage(), (System.nanoTime() - t0) / 1e6); }
            t0 = System.nanoTime();
            HttpResponse<String> r = c.send(HttpRequest.newBuilder(URI.create(base + "/late-body")).timeout(Duration.ofMillis(300)).build(), HttpResponse.BodyHandlers.ofString());
            System.out.printf("  request.timeout 300ms, 헤더는 바로·본문은 1.5초 뒤 → %d \"%s\" (%.0f ms) ← JDK 25에선 시간 제한이 본문엔 안 걸림(26부터 걸림)%n", r.statusCode(), r.body(), (System.nanoTime() - t0) / 1e6);
        }
    }

    // ⑦ ------------------------------------------------------------------
    static void async(String base) throws Exception {
        System.out.println("\n⑦ 응답 200ms짜리 요청 여러 개");
        URI slow = URI.create(base + "/slow");
        try (HttpClient c = HttpClient.newHttpClient()) {
            c.send(HttpRequest.newBuilder(slow).build(), HttpResponse.BodyHandlers.discarding());   // 데우기
            long t0 = System.nanoTime();
            for (int i = 0; i < 5; i++) c.send(HttpRequest.newBuilder(slow).build(), HttpResponse.BodyHandlers.discarding());
            System.out.printf("  차례로 5개 send()                      → %5.0f ms%n", (System.nanoTime() - t0) / 1e6);
            t0 = System.nanoTime();
            List<CompletableFuture<Integer>> fs = new ArrayList<>();
            for (int i = 0; i < 50; i++) fs.add(c.sendAsync(HttpRequest.newBuilder(slow).build(), HttpResponse.BodyHandlers.discarding()).thenApply(HttpResponse::statusCode));
            long ok = fs.stream().map(CompletableFuture::join).filter(s -> s == 200).count();
            System.out.printf("  sendAsync 50개 + CompletableFuture     → %5.0f ms (200 응답 %d개)%n", (System.nanoTime() - t0) / 1e6, ok);
            t0 = System.nanoTime();
            try (ExecutorService vt = Executors.newVirtualThreadPerTaskExecutor()) {
                List<Future<Integer>> vs = new ArrayList<>();
                for (int i = 0; i < 50; i++) vs.add(vt.submit(() -> c.send(HttpRequest.newBuilder(slow).build(), HttpResponse.BodyHandlers.discarding()).statusCode()));
                long ok2 = 0;
                for (Future<Integer> f : vs) if (f.get() == 200) ok2++;
                System.out.printf("  가상 스레드 50개가 각자 send()          → %5.0f ms (200 응답 %d개)%n", (System.nanoTime() - t0) / 1e6, ok2);
            }
        }
    }
}

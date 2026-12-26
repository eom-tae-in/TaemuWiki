package kit;

import java.net.ProxySelector;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** 서버를 이 컴퓨터(127.0.0.1)의 빈 포트에 켜고, 진짜 HTTP로 불러요. */
public final class Web {
    private Web() { }

    /** 켜진 서버 하나. */
    public record Server(ConfigurableApplicationContext app, int port) implements AutoCloseable {
        public String url(String path) { return "http://127.0.0.1:" + port + path; }
        public <T> T get(Class<T> type) { return app.getBean(type); }
        public Caller caller() { return new Caller(url("")); }
        @Override public void close() { app.close(); }
    }

    public static Server start(Class<?> config, String... props) { return start(new Class<?>[]{config}, props); }

    public static Server start(Class<?>[] config, String... props) {
        try { return open(config, props); }
        catch (RuntimeException e) { Throwable t = e; while (t.getCause() != null) t = t.getCause(); System.err.println("서버가 안 켜졌어요: " + t); throw e; }
    }
    private static Server open(Class<?>[] config, String... props) {
        var app = new SpringApplicationBuilder(config).web(WebApplicationType.SERVLET).registerShutdownHook(false)
                .properties("server.port=0", "server.address=127.0.0.1", "spring.main.banner-mode=off", "logging.level.root=OFF", "spring.jmx.enabled=false")
                .properties(props).run();
        return new Server(app, Integer.parseInt(app.getEnvironment().getProperty("local.server.port")));
    }

    /** 답 하나. */
    public record Reply(int status, HttpResponse<String> raw) {
        public String header(String name) { return raw.headers().firstValue(name).orElse(""); }
        public List<String> headers(String name) { return raw.headers().allValues(name); }
        public String body() { return raw.body(); }
        /** 이동하라는 주소에 붙은 값. */
        public String query(String name) { return Web.query(header("Location"), name); }
        /** 이동할 주소에서 값은 떼고 길만. */
        public String goesTo() { String l = header("Location"); int q = l.indexOf('?'); l = q < 0 ? l : l.substring(0, q); return l.replaceFirst("^http://127\\.0\\.0\\.1:\\d+", ""); }
    }

    /** 부르는 쪽 하나. 쿠키 통이 하나 있고, 이동하라는 답을 저절로 따라가지 않아요. */
    public static final class Caller {
        private static final HttpClient HTTP = HttpClient.newBuilder().proxy(new ProxySelector() {
            @Override public List<java.net.Proxy> select(URI uri) { return List.of(java.net.Proxy.NO_PROXY); }
            @Override public void connectFailed(URI uri, java.net.SocketAddress a, java.io.IOException e) { }
        }).followRedirects(HttpClient.Redirect.NEVER).build();
        public final Map<String, String> cookies = new LinkedHashMap<>();
        private final String base;
        private String[] always = {};
        private HttpClient http = HTTP;
        public Caller(String base) { this.base = base; }
        /** https로 부르는 쪽. 이름으로 부르고(Tls.hosts), 인증서를 가지고 있으면 함께 내요. */
        public Caller(String base, javax.net.ssl.SSLContext how) { this(base); http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).followRedirects(HttpClient.Redirect.NEVER).sslContext(how).build(); }
        /** 요청마다 이 토큰을 붙이는 새 부르는 쪽. 쿠키 통은 비어 있어요. */
        public Caller with(String token) {
            var c = new Caller(base); c.http = http; c.always = new String[]{"Authorization", token.startsWith("Bearer ") ? token : "Bearer " + token}; return c;
        }
        public Reply post(String path) { return send("POST", path, null); }

        /** 머리글은 이름, 값, 이름, 값 순서로 적어요. */
        public Reply get(String path, String... headers) { return send("GET", path, null, headers); }
        public Reply post(String path, Map<String, String> form, String... headers) {
            var all = new ArrayList<>(List.of("Content-Type", "application/x-www-form-urlencoded")); all.addAll(List.of(headers));
            return send("POST", path, form(form), all.toArray(String[]::new));
        }
        public Reply json(String method, String path, String body, String... headers) {
            var all = new ArrayList<>(List.of("Content-Type", "application/json")); all.addAll(List.of(headers));
            return send(method, path, body, all.toArray(String[]::new));
        }
        public Reply send(String method, String path, String body, String... headers) {
            var req = HttpRequest.newBuilder(URI.create(path.startsWith("http") ? path : base + path))
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            for (int i = 0; i < always.length; i += 2) req.header(always[i], always[i + 1]);
            for (int i = 0; i < headers.length; i += 2) req.header(headers[i], headers[i + 1]);
            if (!cookies.isEmpty()) req.header("Cookie", cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("; ")));
            try {
                var res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
                for (String c : res.headers().allValues("Set-Cookie")) {
                    String pair = c.split(";", 2)[0]; int eq = pair.indexOf('=');
                    if (eq == pair.length() - 1 || c.contains("Max-Age=0")) cookies.remove(pair.substring(0, eq)); else cookies.put(pair.substring(0, eq), pair.substring(eq + 1));
                }
                return new Reply(res.statusCode(), res);
            } catch (Exception e) { throw new IllegalStateException(e); }
        }
    }

    public static String form(Map<String, String> values) {
        return values.entrySet().stream().map(e -> enc(e.getKey()) + "=" + enc(e.getValue())).collect(Collectors.joining("&"));
    }
    public static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    public static String query(String url, String name) {
        int q = url.indexOf('?'); if (q < 0) return null;
        for (String p : url.substring(q + 1).split("&")) if (p.startsWith(name + "=")) return URLDecoder.decode(p.substring(name.length() + 1), StandardCharsets.UTF_8);
        return null;
    }
}

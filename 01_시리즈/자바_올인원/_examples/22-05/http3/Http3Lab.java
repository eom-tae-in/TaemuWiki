import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Version;
import java.net.http.HttpOption;
import java.net.http.HttpOption.Http3DiscoveryMode;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

/**
 * 22-05 HTTP/3 — JDK 26 이상에서만 컴파일돼요. JDK에는 HTTP/3 서버가 없어서 Caddy(도커)를 상대로 써요.
 * ⑧ 발견 방식별로 실제 쓰인 버전  ⑨ HTTP/3가 없는 서버에서 내려가기  ⑩ 한 연결 위의 여러 요청
 */
public class Http3Lab {
    static final String NAME = "http3-lab";
    static final URI H3 = URI.create("https://localhost:8443/");
    static final URI NO_H3 = URI.create("https://localhost:8444/");

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : "http3";
        docker("rm", "-f", NAME);
        docker("run", "-d", "--name", NAME, "--network", "host", "-v", java.nio.file.Path.of(dir).toAbsolutePath() + "/Caddyfile:/etc/caddy/Caddyfile:ro", "caddy:2-alpine");
        try {
            SSLContext tls = trustCaddy();
            discovery(tls);
            fallback(tls);
            streams(tls);
        } finally {
            docker("rm", "-f", NAME);
        }
    }

    // ⑧ ------------------------------------------------------------------
    static void discovery(SSLContext tls) throws Exception {
        System.out.println("⑧ 어떻게 HTTP/3로 가나 — 같은 주소로 세 번씩 (JDK " + Runtime.version().feature() + ", 서버는 HTTP/1.1·2·3 모두 켬)");
        try (HttpClient c = client(tls, null)) {
            HttpResponse<String> r = c.send(HttpRequest.newBuilder(H3).build(), BodyHandlers.ofString());
            System.out.println("  서버가 보낸 Alt-Svc 헤더 → " + r.headers().firstValue("alt-svc").orElse("없음"));
        }
        row("기본 클라이언트", tls, null, null, null);
        row("클라이언트 version(HTTP_3)", tls, Version.HTTP_3, null, null);
        row("요청 version(HTTP_3)", tls, null, Version.HTTP_3, null);
        row("요청 version(HTTP_3) + ALT_SVC", tls, null, Version.HTTP_3, Http3DiscoveryMode.ALT_SVC);
        row("요청 version(HTTP_3) + HTTP_3_URI_ONLY", tls, null, Version.HTTP_3, Http3DiscoveryMode.HTTP_3_URI_ONLY);
        row("version 없이 ALT_SVC만", tls, null, null, Http3DiscoveryMode.ALT_SVC);
        row("version 없이 HTTP_3_URI_ONLY만", tls, null, null, Http3DiscoveryMode.HTTP_3_URI_ONLY);
    }

    static void row(String name, SSLContext tls, Version clientV, Version reqV, Http3DiscoveryMode mode) throws Exception {
        List<String> got = new ArrayList<>();
        try (HttpClient c = client(tls, clientV)) {
            for (int i = 0; i < 3; i++) {
                got.add(c.send(request(H3, reqV, mode), BodyHandlers.ofString()).version().toString());
                Thread.sleep(200);
            }
        }
        System.out.println("  " + name + " → " + got);
    }

    // ⑨ ------------------------------------------------------------------
    static void fallback(SSLContext tls) throws Exception {
        System.out.println("\n⑨ HTTP/3가 없는 서버(TCP만 열림)로 보내면");
        for (Object[] x : new Object[][] {{"요청 version(HTTP_3), 발견 방식 안 정함", null}, {"ALT_SVC", Http3DiscoveryMode.ALT_SVC}, {"HTTP_3_URI_ONLY", Http3DiscoveryMode.HTTP_3_URI_ONLY}}) {
            try (HttpClient c = client(tls, null)) {
                for (int i = 1; i <= 2; i++) {
                    long t = System.nanoTime();
                    String r;
                    try {
                        r = c.send(request(NO_H3, Version.HTTP_3, (Http3DiscoveryMode) x[1]), BodyHandlers.ofString()).version().toString();
                    } catch (Exception e) {
                        r = e.getClass().getSimpleName() + ": " + e.getMessage();
                    }
                    System.out.println("  " + x[0] + ", " + i + "번째 → " + r + " (" + (System.nanoTime() - t) / 1_000_000 + " ms)");
                }
            }
        }
    }

    // ⑩ ------------------------------------------------------------------
    static void streams(SSLContext tls) throws Exception {
        System.out.println("\n⑩ HTTP/3로 요청 50개를 한꺼번에");
        try (HttpClient c = client(tls, null)) {
            c.send(request(H3, Version.HTTP_3, Http3DiscoveryMode.HTTP_3_URI_ONLY), BodyHandlers.ofString());
            var all = IntStream.range(0, 50).mapToObj(i -> c.sendAsync(request(H3, Version.HTTP_3, Http3DiscoveryMode.HTTP_3_URI_ONLY), BodyHandlers.ofString())).toList();
            CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).join();
            var res = all.stream().map(CompletableFuture::join).toList();
            System.out.println("  버전별 개수 " + res.stream().collect(Collectors.groupingBy(HttpResponse::version, Collectors.counting()))
                    + " | 서로 다른 연결 " + res.stream().map(r -> r.connectionLabel().orElse("?")).distinct().count() + "개 | 서버가 본 프로토콜 " + res.stream().map(HttpResponse::body).distinct().toList());
        }
    }

    static HttpClient client(SSLContext tls, Version v) {
        HttpClient.Builder b = HttpClient.newBuilder().sslContext(tls).connectTimeout(Duration.ofSeconds(5));
        return (v == null ? b : b.version(v)).build();
    }

    static HttpRequest request(URI uri, Version v, Http3DiscoveryMode mode) {
        HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8));
        if (v != null) b.version(v);
        if (mode != null) b.setOption(HttpOption.H3_DISCOVERY, mode);
        return b.build();
    }

    /** Caddy가 만든 실습용 루트 인증서를 꺼내 이 클라이언트만 믿게 해요. */
    static SSLContext trustCaddy() throws Exception {
        String pem = "";
        for (int i = 0; i < 50 && !pem.contains("END CERTIFICATE"); i++) {
            Thread.sleep(200);
            pem = docker("exec", NAME, "cat", "/data/caddy/pki/authorities/local/root.crt");
        }
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, null);
        ks.setCertificateEntry("caddy", CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(pem.getBytes(StandardCharsets.UTF_8))));
        TrustManagerFactory tmf = TrustManagerFactory.getInstance("PKIX");
        tmf.init(ks);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, tmf.getTrustManagers(), null);
        Thread.sleep(1000);
        return ctx;
    }

    static String docker(String... a) throws Exception {
        List<String> cmd = new ArrayList<>(List.of("docker"));
        cmd.addAll(List.of(a));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out;
    }
}

import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsExchange;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * 24-06 TLS와 인증서 실습.
 * 모든 인증서는 work/ 안에서 keytool로 새로 만들고, 서버는 127.0.0.1에서만 열어요. 끝나면 work/를 지워요.
 */
public class TlsLab {
    static final Path W = Path.of("work");
    static final char[] PW = "changeit".toCharArray();
    static final InetAddress LOOP = InetAddress.getLoopbackAddress();
    static String keytool;

    public static void main(String[] args) throws Exception {
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        keytool = Path.of(javaBin).resolveSibling("keytool").toString();
        if (args.length > 0 && args[0].equals("debug")) {
            debugChild();
            return;
        }
        clean();
        Files.createDirectories(W);
        try {
            run(javaBin);
        } finally {
            if (System.getenv("KEEPWORK") == null) clean();
        }
    }

    static void run(String javaBin) throws Exception {
        System.out.println("① keytool로 연습용 인증 기관(CA)과 인증서 만들기");
        makeCerts();
        X509Certificate ca = (X509Certificate) ks("ca.p12").getCertificate("ca");
        KeyStore serverKs = ks("server.p12");
        java.security.cert.Certificate[] chain = serverKs.getCertificateChain("server");
        X509Certificate leaf = (X509Certificate) chain[0];
        System.out.println("  키스토어 형식(기본): " + KeyStore.getDefaultType() + " | server.p12 안: "
                + entries(serverKs));
        System.out.println("  CA     : " + ca.getSubjectX500Principal().getName() + " | 스스로 서명? "
                + ca.getSubjectX500Principal().equals(ca.getIssuerX500Principal()) + " | CA 표시(basicConstraints) "
                + (ca.getBasicConstraints() >= 0));
        System.out.println("  서버   : " + leaf.getSubjectX500Principal().getName() + " ← 발급자 "
                + leaf.getIssuerX500Principal().getName());
        System.out.println("           버전 " + leaf.getVersion() + ", 서명 " + leaf.getSigAlgName() + ", 공개키 "
                + leaf.getPublicKey().getAlgorithm() + ", SAN " + san(leaf) + ", 용도 "
                + leaf.getExtendedKeyUsage() + " (serverAuth), CA? " + (leaf.getBasicConstraints() >= 0));
        System.out.println("           유효 기간 남은 날: " + daysLeft(leaf) + "일 | 서버 인증서 체인 길이 " + chain.length);
        KeyStore cacerts = KeyStore.getInstance(
                Path.of(System.getProperty("java.home"), "lib", "security", "cacerts").toFile(), PW);
        System.out.println("  JDK 기본 트러스트스토어(cacerts)에 든 인증 기관 수: " + cacerts.size()
                + " — 우리 CA가 있나? " + (cacerts.getCertificateAlias(ca) != null));
        System.out.println();

        HttpsServer good = serve(ctx("server.p12", null), false);
        HttpsServer wrong = serve(ctx("wronghost.p12", null), false);
        HttpsServer expired = serve(ctx("expired.p12", null), false);
        HttpsServer stranger = serve(ctx("stranger.p12", null), false);
        HttpsServer mtls = serve(ctx("server.p12", "trust.p12"), true);
        try {
            SSLContext trustLab = ctx(null, "trust.p12");

            System.out.println("② 기본 설정의 HttpClient로 접속 — JDK는 우리 CA를 몰라요");
            System.out.println("  " + get(null, url(good, "localhost")));
            System.out.println();

            System.out.println("③ 우리 CA를 넣은 트러스트스토어로 접속");
            System.out.println("  https://localhost  → " + get(trustLab, url(good, "localhost")));
            System.out.println("  https://127.0.0.1  → " + get(trustLab, url(good, "127.0.0.1")) + " (SAN에 IP가 있어서)");
            System.out.println();

            System.out.println("④ 이름이 다른 인증서(SAN = shop.example.test)를 쓰는 서버에 localhost로 접속");
            System.out.println("  HttpClient                       → " + get(trustLab, url(wrong, "localhost")));
            System.out.println("  SSLSocket(이름 확인 설정 안 함)  → " + rawSocket(trustLab, wrong, false));
            System.out.println("  SSLSocket(HTTPS 이름 확인 켬)    → " + rawSocket(trustLab, wrong, true));
            System.out.println();

            X509Certificate exp = (X509Certificate) ks("expired.p12").getCertificateChain("expired")[0];
            System.out.println("⑤ 만료된 인증서 (만료 후 " + (-daysLeft(exp)) + "일 지남)");
            System.out.println("  " + get(trustLab, url(expired, "localhost")));
            System.out.println();

            System.out.println("⑥ 모르는 사람이 스스로 서명한 인증서(이름은 localhost라고 주장)");
            System.out.println("  우리 트러스트스토어         → " + get(trustLab, url(stranger, "localhost")));
            SSLContext trustAll = SSLContext.getInstance("TLS");
            trustAll.init(null, new TrustManager[] {new TrustEverything()}, null);
            System.out.println("  '모두 믿기' TrustManager    → " + get(trustAll, url(stranger, "localhost"))
                    + "  ← 가짜 서버인데 통과");
            System.out.println();

            System.out.println("⑦ 상호 TLS(mTLS) — 서버가 클라이언트 인증서를 요구");
            System.out.println("  클라이언트 인증서 없이   → " + get(trustLab, url(mtls, "localhost")));
            System.out.println("  client.p12를 들고        → " + get(ctx("client.p12", "trust.p12"), url(mtls, "localhost")));
            System.out.println();

            System.out.println("⑧ 프로토콜 버전");
            System.out.println("  TLSv1.1만 허용한 클라이언트 → " + get(trustLab, url(good, "localhost"), "TLSv1.1"));
            System.out.println("  TLSv1.2만 허용한 클라이언트 → " + get(trustLab, url(good, "localhost"), "TLSv1.2"));
            String disabled = Security.getProperty("jdk.tls.disabledAlgorithms");
            System.out.println("  jdk.tls.disabledAlgorithms 앞부분: "
                    + disabled.substring(0, Math.min(60, disabled.length())) + "…");
            System.out.println();
        } finally {
            for (HttpsServer s : List.of(good, wrong, expired, stranger, mtls)) s.stop(0);
        }

        handshakeCost();

        System.out.println("⑩ 핸드셰이크 기록(-Djavax.net.debug=ssl:handshake, 같은 SSLContext로 두 번 접속)");
        Process p = new ProcessBuilder(javaBin, "-Djavax.net.debug=ssl:handshake", "-Dstdout.encoding=UTF-8",
                "TlsLab.java", "debug").redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        p.waitFor();
        printHandshake(lines);
    }

    // ---------- 인증서 만들기 ----------

    static void makeCerts() throws Exception {
        kt("-genkeypair", "-alias", "ca", "-keyalg", "EC", "-dname", "CN=Lab Root CA, O=Java Factory",
                "-ext", "bc:c", "-validity", "3650", "-keystore", "ca.p12", "-storepass", "changeit");
        kt("-exportcert", "-rfc", "-alias", "ca", "-keystore", "ca.p12", "-storepass", "changeit", "-file", "ca.pem");
        kt("-importcert", "-noprompt", "-alias", "labca", "-file", "ca.pem", "-keystore", "trust.p12",
                "-storepass", "changeit");
        leaf("server", "CN=localhost", "san=dns:localhost,ip:127.0.0.1", "serverAuth", "90", null);
        leaf("wronghost", "CN=shop.example.test", "san=dns:shop.example.test", "serverAuth", "90", null);
        leaf("expired", "CN=localhost", "san=dns:localhost,ip:127.0.0.1", "serverAuth", "10", "-30d");
        leaf("client", "CN=batch-worker-1, O=Java Factory", null, "clientAuth", "90", null);
        kt("-genkeypair", "-alias", "stranger", "-keyalg", "EC", "-dname", "CN=localhost",
                "-ext", "san=dns:localhost,ip:127.0.0.1", "-validity", "90", "-keystore", "stranger.p12",
                "-storepass", "changeit");
        System.out.println("  만든 파일: " + String.join(" ", files()));
    }

    static void leaf(String name, String dn, String san, String eku, String validity, String start) throws Exception {
        String store = name + ".p12";
        kt("-genkeypair", "-alias", name, "-keyalg", "EC", "-dname", dn, "-keystore", store, "-storepass", "changeit");
        kt("-certreq", "-alias", name, "-keystore", store, "-storepass", "changeit", "-file", name + ".csr");
        List<String> g = new ArrayList<>(List.of("-gencert", "-rfc", "-alias", "ca", "-keystore", "ca.p12",
                "-storepass", "changeit", "-infile", name + ".csr", "-outfile", name + ".pem", "-validity", validity,
                "-ext", "ku:c=digitalSignature", "-ext", "eku=" + eku));
        if (san != null) g.addAll(List.of("-ext", san));
        if (start != null) g.addAll(List.of("-startdate", start));
        kt(g.toArray(String[]::new));
        kt("-importcert", "-noprompt", "-alias", "ca", "-file", "ca.pem", "-keystore", store, "-storepass", "changeit");
        kt("-importcert", "-noprompt", "-alias", name, "-file", name + ".pem", "-keystore", store,
                "-storepass", "changeit");
    }

    static void kt(String... a) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add(keytool);
        cmd.addAll(List.of(a));
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new IllegalStateException("keytool " + String.join(" ", a) + "\n" + out);
    }

    // ---------- 서버 · 클라이언트 ----------

    static KeyStore ks(String f) throws Exception {
        return KeyStore.getInstance(W.resolve(f).toFile(), PW);
    }

    /** keyStore: 내가 내밀 인증서(없으면 null), trustStore: 내가 믿을 CA(없으면 JDK 기본 cacerts). */
    static SSLContext ctx(String keyStore, String trustStore) throws Exception {
        KeyManagerFactory kmf = null;
        if (keyStore != null) {
            kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(ks(keyStore), PW);
        }
        TrustManagerFactory tmf = null;
        if (trustStore != null) {
            tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks(trustStore));
        }
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(kmf == null ? null : kmf.getKeyManagers(), tmf == null ? null : tmf.getTrustManagers(), null);
        return c;
    }

    static HttpsServer serve(SSLContext c, boolean needClientAuth) throws Exception {
        HttpsServer s = HttpsServer.create(new InetSocketAddress(LOOP, 0), 0);
        s.setHttpsConfigurator(new HttpsConfigurator(c) {
            @Override
            public void configure(HttpsParameters p) {
                SSLParameters sp = c.getDefaultSSLParameters();
                sp.setNeedClientAuth(needClientAuth);
                p.setSSLParameters(sp);
            }
        });
        s.createContext("/", ex -> {
            String who = "익명";
            try {
                who = ((HttpsExchange) ex).getSSLSession().getPeerPrincipal().getName();
            } catch (SSLPeerUnverifiedException e) {
                // 클라이언트 인증서 없음
            }
            byte[] b = ("안녕, " + who).getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream o = ex.getResponseBody()) {
                o.write(b);
            }
        });
        s.start();
        return s;
    }

    static String url(HttpsServer s, String host) {
        return "https://" + host + ":" + s.getAddress().getPort() + "/";
    }

    static String get(SSLContext c, String url) {
        return get(c, url, null);
    }

    static String get(SSLContext c, String url, String onlyProtocol) {
        HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5));
        if (c != null) b.sslContext(c);
        if (onlyProtocol != null) {
            SSLParameters p = new SSLParameters();
            p.setProtocols(new String[] {onlyProtocol});
            b.sslParameters(p);
        }
        try (HttpClient hc = b.build()) {
            HttpResponse<String> r = hc.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5))
                    .build(), HttpResponse.BodyHandlers.ofString());
            String tls = r.sslSession().map(s -> s.getProtocol() + ", " + s.getCipherSuite()).orElse("?");
            return r.statusCode() + " '" + r.body() + "' (" + tls + ")";
        } catch (Exception e) {
            return "실패 " + why(e);
        }
    }

    static String rawSocket(SSLContext c, HttpsServer server, boolean verifyHost) {
        try (SSLSocket s = (SSLSocket) c.getSocketFactory().createSocket("localhost", server.getAddress().getPort())) {
            if (verifyHost) {
                SSLParameters p = s.getSSLParameters();
                p.setEndpointIdentificationAlgorithm("HTTPS");
                s.setSSLParameters(p);
            }
            s.startHandshake();
            X509Certificate peer = (X509Certificate) s.getSession().getPeerCertificates()[0];
            return "핸드셰이크 성공, 상대 인증서 " + peer.getSubjectX500Principal().getName();
        } catch (Exception e) {
            return "실패 " + why(e);
        }
    }

    /** 맨 위 TLS 예외의 메시지와, 가장 안쪽 원인을 짧게 보여 줘요. */
    static String why(Throwable e) {
        Throwable top = e;
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SSLException) {
                top = t;
                break;
            }
        }
        Throwable root = top;
        while (root.getCause() != null) root = root.getCause();
        String s = top.getClass().getSimpleName() + ": " + shortMsg(top);
        if (root != top && !shortMsg(root).equals(shortMsg(top))) s += " ← 가장 안쪽 원인 " + root.getClass().getSimpleName() + ": " + shortMsg(root);
        return s;
    }

    static String shortMsg(Throwable t) {
        return String.valueOf(t.getMessage()).replaceAll("(\\w+\\.)+\\w+Exception: ", "");
    }

    static final class TrustEverything implements X509TrustManager {
        // ⚠️ 절대 운영 코드에 쓰지 마세요: 어떤 인증서든 믿어요.
        @Override public void checkClientTrusted(X509Certificate[] chain, String authType) { }
        @Override public void checkServerTrusted(X509Certificate[] chain, String authType) { }
        @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
    }

    // ---------- ⑨ 핸드셰이크 비용 ----------

    static void handshakeCost() throws Exception {
        SSLServerSocket ss = echoServer(ctx("server.p12", null), null);
        int port = ss.getLocalPort();
        try {
            int n = 40;
            SSLContext[] fresh = new SSLContext[2 * n];
            for (int i = 0; i < fresh.length; i++) fresh[i] = ctx(null, "trust.p12");
            SSLContext shared = ctx(null, "trust.p12");
            for (int i = 0; i < n; i++) {           // 워밍업
                conn(fresh[n + i], port, 1);
                conn(shared, port, 1);
                conn(shared, port, 20);
            }
            long full = 0, resumed = 0;
            for (int i = 0; i < n; i++) {
                full += conn(fresh[i], port, 1);
                resumed += conn(shared, port, 1);
            }
            long many = conn(shared, port, 1001) - conn(shared, port, 1);
            System.out.printf("⑨ 비용(같은 컴퓨터 안, %d번 평균)%n", n);
            System.out.printf("  새 연결 + 전체 핸드셰이크(새 SSLContext) : %.2f ms%n", full / 1e6 / n);
            System.out.printf("  새 연결 + 세션 재개(같은 SSLContext)     : %.2f ms%n", resumed / 1e6 / n);
            System.out.printf("  이미 열린 연결로 1바이트 왕복            : %.3f ms%n", many / 1e6 / 1000);
            System.out.println();
        } finally {
            ss.close();
        }
    }

    static SSLServerSocket echoServer(SSLContext c, String threadName) throws IOException {
        SSLServerSocket ss = (SSLServerSocket) c.getServerSocketFactory().createServerSocket(0, 50, LOOP);
        Thread.ofPlatform().daemon().name(threadName == null ? "echo" : threadName).start(() -> {
            while (!ss.isClosed()) {
                try (Socket so = ss.accept()) {
                    so.setTcpNoDelay(true);
                    InputStream in = so.getInputStream();
                    OutputStream out = so.getOutputStream();
                    int b;
                    while ((b = in.read()) != -1) {
                        out.write(b);
                        out.flush();
                    }
                } catch (IOException e) {
                    // 클라이언트가 끊으면 다음 연결로
                }
            }
        });
        return ss;
    }

    static long conn(SSLContext c, int port, int roundTrips) throws IOException {
        long t0 = System.nanoTime();
        try (SSLSocket s = (SSLSocket) c.getSocketFactory().createSocket(LOOP, port)) {
            s.setTcpNoDelay(true);
            OutputStream o = s.getOutputStream();
            InputStream in = s.getInputStream();
            for (int i = 0; i < roundTrips; i++) {
                o.write(42);
                o.flush();
                if (in.read() != 42) throw new IOException("echo mismatch");
            }
        }
        return System.nanoTime() - t0;
    }

    // ---------- ⑩ 핸드셰이크 기록 (자식 JVM) ----------

    static void debugChild() throws Exception {
        SSLServerSocket ss = echoServer(ctx("server.p12", null), "server");
        SSLContext c = ctx(null, "trust.p12");
        for (int i = 1; i <= 2; i++) {
            System.err.println("=== CONNECTION " + i);
            conn(c, ss.getLocalPort(), 1);
            Thread.sleep(200);
        }
        ss.close();
    }

    static void printHandshake(List<String> lines) {
        int conn = 0;
        List<String> client = new ArrayList<>(), server = new ArrayList<>();
        String section = "";
        String[] info = new String[4];          // pre_shared_key, 버전, 키 교환 그룹, 암호 스위트
        for (String line : lines) {
            if (line.startsWith("=== CONNECTION")) {
                if (conn > 0) flush(conn, client, server, info);
                conn++;
                client.clear();
                server.clear();
                info = new String[] {"false", "?", "?", "?"};
                continue;
            }
            if (conn == 0) continue;
            String[] f = line.split("\\|");
            if (f.length >= 7 && f[0].equals("javax.net.ssl")) {
                String msg = f[6];
                if (msg.startsWith("Produced ") || msg.startsWith("Consuming ")) {
                    section = msg;
                    String m = msg.replaceAll(" (stateless post-handshake |handshake )?message.*$", "")
                            .replace("Produced ", "보냄 ").replace("Consuming ", "받음 ");
                    (f[3].equals("server") ? server : client).add(m);
                }
            } else if (section.startsWith("Produced ClientHello") && line.contains("\"pre_shared_key (41)\"")) {
                info[0] = "true";
            } else if (section.startsWith("Consuming ServerHello")) {
                if (line.contains("\"selected version\"")) info[1] = line.replaceAll(".*\\[(.*)\\].*", "$1");
                if (line.contains("\"named group\"")) info[2] = line.replaceAll(".*: ", "").trim();
                if (line.contains("\"cipher suite\"")) info[3] = line.replaceAll(".*: \"([A-Z0-9_]+).*", "$1");
            }
        }
        if (conn > 0) flush(conn, client, server, info);
    }

    static void flush(int conn, List<String> client, List<String> server, String[] info) {
        System.out.println("  연결 " + conn + ": ClientHello에 pre_shared_key(세션 재개 표)? " + info[0] + " | 정한 것: "
                + info[1] + ", 키 교환 " + info[2] + ", " + info[3]);
        System.out.println("    클라이언트: " + String.join(" → ", client));
        System.out.println("    서버      : " + String.join(" → ", server));
    }

    // ---------- 도우미 ----------

    static String san(X509Certificate c) throws Exception {
        List<String> out = new ArrayList<>();
        for (List<?> e : c.getSubjectAlternativeNames()) {
            out.add(((Integer) e.get(0) == 2 ? "DNS:" : (Integer) e.get(0) == 7 ? "IP:" : e.get(0) + ":") + e.get(1));
        }
        return out.toString();
    }

    static long daysLeft(X509Certificate c) {
        return Duration.between(Instant.now(), c.getNotAfter().toInstant()).toDays();
    }

    static String entries(KeyStore k) throws Exception {
        List<String> out = new ArrayList<>();
        for (String a : java.util.Collections.list(k.aliases())) {
            if (k.isKeyEntry(a)) out.add(a + "=개인키+체인" + k.getCertificateChain(a).length);
            else out.add(a + "=믿는 인증서");
        }
        out.sort(Comparator.naturalOrder());
        return String.join(", ", out);
    }

    static List<String> files() throws IOException {
        try (Stream<Path> s = Files.list(W)) {
            return s.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

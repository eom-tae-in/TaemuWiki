import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.security.*;
import java.security.cert.*;
import java.util.concurrent.Executors;
import javax.net.ssl.*;

/** 8443: 손님의 인증서를 꼭 요구하는 Java 서버.  8080: nginx 뒤에서 머리말의 이름을 그대로 믿는 서버 */
public class Need {
    public static void main(String[] a) throws Exception {
        var pw = "changeit".toCharArray();
        var mine = KeyStore.getInstance("PKCS12");                        // 내가 내밀 인증서와 개인 키
        try (var in = Files.newInputStream(Path.of("/certs/api.p12"))) { mine.load(in, pw); }
        var keys = KeyManagerFactory.getInstance("PKIX"); keys.init(mine, pw);

        var ok = KeyStore.getInstance("PKCS12"); ok.load(null, null);      // 손님으로 받아 줄 기관
        try (var in = Files.newInputStream(Path.of("/certs/peers.crt"))) {
            ok.setCertificateEntry("peers", CertificateFactory.getInstance("X.509").generateCertificate(in)); }
        var trust = TrustManagerFactory.getInstance("PKIX"); trust.init(ok);

        var tls = SSLContext.getInstance("TLS");
        tls.init(keys.getKeyManagers(), trust.getTrustManagers(), null);
        var https = HttpsServer.create(new InetSocketAddress(8443), 0);
        https.setHttpsConfigurator(new HttpsConfigurator(tls) {
            @Override public void configure(HttpsParameters p) {
                var s = tls.getDefaultSSLParameters(); s.setNeedClientAuth(true); p.setSSLParameters(s); } });
        https.createContext("/", x -> say(x, "안녕하세요, " + ((HttpsExchange) x).getSSLSession().getPeerPrincipal()));
        https.setExecutor(Executors.newVirtualThreadPerTaskExecutor()); https.start();

        var http = HttpServer.create(new InetSocketAddress(8080), 0);
        http.createContext("/", x -> say(x, "머리말의 이름: " + x.getRequestHeaders().getFirst("X-Client-Name")));
        http.start();
    }
    static void say(HttpExchange x, String text) throws IOException {
        var b = (text + "\n").getBytes("UTF-8");
        x.sendResponseHeaders(200, b.length); try (var o = x.getResponseBody()) { o.write(b); }
    }
}

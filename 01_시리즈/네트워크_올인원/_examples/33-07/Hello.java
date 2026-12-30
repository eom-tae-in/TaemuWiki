import java.net.URI;
import java.net.http.*;
import java.net.http.HttpOption.Http3DiscoveryMode;
import java.nio.file.*;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import javax.net.ssl.*;

/** JDK 26의 HttpClient로 HTTP/3를 골라 불러요.   java Hello.java first|both|alt|only [quiet]   quiet면 서버가 Alt-Svc를 안 알려 줘요 */
class Hello {
    public static void main(String[] args) throws Exception {
        var way = args[0];
        var client = HttpClient.newBuilder().sslContext(trust()).connectTimeout(Duration.ofSeconds(5));
        var request = HttpRequest.newBuilder(URI.create("https://bike.example.com/hello" + (args.length > 1 ? "?" + args[1] : "")));
        switch (way) {
            case "first" -> request.version(HttpClient.Version.HTTP_3);                                  // HTTP/3를 먼저, 안 되면 다른 버전
            case "both" -> client.version(HttpClient.Version.HTTP_3);                                    // 둘을 함께 걸어 먼저 된 것
            case "alt" -> { request.version(HttpClient.Version.HTTP_3); request.setOption(HttpOption.H3_DISCOVERY, Http3DiscoveryMode.ALT_SVC); }      // 서버가 알려 준 뒤부터
            case "only" -> { request.version(HttpClient.Version.HTTP_3); request.setOption(HttpOption.H3_DISCOVERY, Http3DiscoveryMode.HTTP_3_URI_ONLY); }
        }
        try (var http = client.build()) {
            for (int i = 1; i <= 3; i++) {
                long t = System.nanoTime(); String said;
                try { said = http.send(request.build(), HttpResponse.BodyHandlers.ofString()).body().strip(); } catch (Exception e) { said = e.toString(); }
                System.out.printf("%-5s %d번째  %,5dms  %s%n", way, i, (System.nanoTime() - t) / 1_000_000, said);
            }
        }
    }

    /** 실습 서버가 만든 인증서만 믿어요 */
    static SSLContext trust() throws Exception {
        var store = KeyStore.getInstance(KeyStore.getDefaultType()); store.load(null);
        try (var in = Files.newInputStream(Path.of("/srv/ca.pem"))) { store.setCertificateEntry("bike", CertificateFactory.getInstance("X.509").generateCertificate(in)); }
        var tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()); tmf.init(store);
        var tls = SSLContext.getInstance("TLS"); tls.init(null, tmf.getTrustManagers(), null); return tls;
    }
}

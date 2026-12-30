import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import javax.net.ssl.*;

/** 내 인증서를 내밀며 부르는 손님.  java Call.java <주소> [내 인증서.p12] */
public class Call {
    public static void main(String[] a) throws Exception {
        var pw = "changeit".toCharArray();
        KeyManager[] me = null;                                           // 비우면 아무것도 내밀지 않아요
        if (a.length > 1) {
            var mine = KeyStore.getInstance("PKCS12");
            try (var in = Files.newInputStream(Path.of(a[1]))) { mine.load(in, pw); }
            var f = KeyManagerFactory.getInstance("PKIX"); f.init(mine, pw);
            me = f.getKeyManagers();
        }
        var roots = KeyStore.getInstance("PKCS12"); roots.load(null, null);
        try (var in = Files.newInputStream(Path.of("/certs/root.crt"))) {
            roots.setCertificateEntry("root", CertificateFactory.getInstance("X.509").generateCertificate(in)); }
        var trust = TrustManagerFactory.getInstance("PKIX"); trust.init(roots);

        var tls = SSLContext.getInstance("TLS");
        tls.init(me, trust.getTrustManagers(), null);
        try (var client = HttpClient.newBuilder().sslContext(tls).build()) {
            var r = client.send(HttpRequest.newBuilder(URI.create(a[0])).build(), HttpResponse.BodyHandlers.ofString());
            System.out.println(r.statusCode() + " " + r.body().replaceAll("(?s)<[^>]*>|\\s+", " ").strip());
        } catch (java.io.IOException e) { System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage()); }
    }
}

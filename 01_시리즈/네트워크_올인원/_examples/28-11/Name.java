import java.io.FileInputStream;
import java.net.*;
import java.net.http.*;
import java.security.KeyStore;
import javax.net.ssl.*;

/** 믿는 곳이 서명했지만 이름이 다른 인증서를 자바가 받는지 봐요.  java Name.java 저장소.p12
    저장소에는 stock.example.net의 인증서가 있어요. localhost라는 이름으로 불러요 */
class Name {
    public static void main(String[] a) throws Exception {
        var store = KeyStore.getInstance("PKCS12"); store.load(new FileInputStream(a[0]), "lab-pass".toCharArray());
        var keys = KeyManagerFactory.getInstance("PKIX"); keys.init(store, "lab-pass".toCharArray());
        var trust = TrustManagerFactory.getInstance("PKIX"); trust.init(store);
        var tls = SSLContext.getInstance("TLS"); tls.init(keys.getKeyManagers(), trust.getTrustManagers(), null);
        var door = (SSLServerSocket) tls.getServerSocketFactory().createServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread.ofPlatform().daemon().start(() -> { while (true) try (var s = (SSLSocket) door.accept()) { s.startHandshake(); s.getInputStream().read(); s.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n".getBytes()); } catch (Exception e) { } });
        show("SSLSocket 그대로", () -> socket(tls, door.getLocalPort(), false));
        show("SSLSocket에 이름 확인을 켬", () -> socket(tls, door.getLocalPort(), true));
        show("HttpClient", () -> HttpClient.newBuilder().sslContext(tls).build().send(HttpRequest.newBuilder(URI.create("https://localhost:" + door.getLocalPort() + "/")).build(), HttpResponse.BodyHandlers.discarding()).statusCode());
    }

    static Object socket(SSLContext tls, int port, boolean name) throws Exception {
        try (var s = (SSLSocket) tls.getSocketFactory().createSocket("localhost", port)) {
            if (name) { var p = s.getSSLParameters(); p.setEndpointIdentificationAlgorithm("HTTPS"); s.setSSLParameters(p); }
            s.startHandshake(); return s.getSession().getProtocol();
        }
    }

    interface Work { Object run() throws Exception; }
    static void show(String label, Work w) { try { w.run(); System.out.println(label + ": 연결됨"); } catch (Exception e) { System.out.println(label + ": 끊음(" + e.getMessage() + ")"); } }
}

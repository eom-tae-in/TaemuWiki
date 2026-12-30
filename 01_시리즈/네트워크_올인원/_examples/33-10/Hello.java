import java.io.*;
import java.net.*;
import java.security.cert.X509Certificate;
import javax.net.ssl.*;

/** TLS 첫 인사(ClientHello)를 보내고 연결이 되는지 봐요.   java Hello.java 주소 포트 */
class Hello {
    public static void main(String[] a) throws Exception {
        var any = new X509TrustManager() {                                   // 실습 서버의 인증서를 그냥 믿어요. 진짜 코드에서는 하지 않아요
            public void checkClientTrusted(X509Certificate[] c, String s) {} public void checkServerTrusted(X509Certificate[] c, String s) {} public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; } };
        var tls = SSLContext.getInstance("TLS"); tls.init(null, new TrustManager[] { any }, null);
        var raw = new Socket(); raw.connect(new InetSocketAddress(a[0], Integer.parseInt(a[1])), 3000); raw.setSoTimeout(3000);
        try (var s = (SSLSocket) tls.getSocketFactory().createSocket(raw, "api.example.com", 443, true)) {
            s.startHandshake(); System.out.printf("JDK %s: 연결됨, %s%n", Runtime.version().feature(), s.getSession().getProtocol());
        } catch (IOException e) { System.out.printf("JDK %s: 실패, %s%n", Runtime.version().feature(), e); }
    }
}

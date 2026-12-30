import java.net.URI;
import java.net.http.*;

/** https로 부르고, 어떤 약속으로 연결됐는지 보거나 왜 거절했는지 봐요.  java Ask.java <주소> */
public class Ask {
    public static void main(String[] a) throws Exception {
        var client = HttpClient.newHttpClient();
        try {
            var r = client.send(HttpRequest.newBuilder(URI.create(a[0])).build(), HttpResponse.BodyHandlers.ofString());
            var s = r.sslSession().orElseThrow();
            System.out.println(r.body().strip() + " | " + s.getProtocol() + " | " + s.getCipherSuite() + " | " + s.getPeerPrincipal());
        } catch (javax.net.ssl.SSLException e) {
            System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}

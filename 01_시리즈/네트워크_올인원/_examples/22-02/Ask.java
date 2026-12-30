import java.net.URI;
import java.net.http.*;
import java.time.Duration;

/** 결제를 한 번 부탁하고, 어떤 오류를 몇 초 만에 봤는지 적어요.  java Ask.java '/pay/31?ms=300' */
public class Ask {
    public static void main(String[] a) {
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofMillis(500)).build();
        long t = System.nanoTime(); String saw;
        try { var r = http.send(HttpRequest.newBuilder(URI.create("http://pay:8080" + a[0])).timeout(Duration.ofSeconds(1)).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()); saw = r.statusCode() + " " + r.body(); }
        catch (Exception e) { saw = e.getClass().getSimpleName() + (sure(e) ? "  → 안 됨" : "  → 모름"); }
        System.out.printf("%.1f초  %s%n", (System.nanoTime() - t) / 1e9, saw);
    }
    /** 연결도 못 했으면 요청이 나가지 않은 거예요. 그 밖의 오류는 됐는지 몰라요 */
    static boolean sure(Exception e) {
        return e instanceof java.net.ConnectException || e instanceof HttpConnectTimeoutException;
    }
}

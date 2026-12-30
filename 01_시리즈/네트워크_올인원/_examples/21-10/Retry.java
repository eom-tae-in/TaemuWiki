import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.UUID;

/** 100ms만 기다리고, 답이 없으면 다시 보내는 손님.  java Retry.java same | new */
public class Retry {
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    public static void main(String[] a) throws Exception {
        String key = UUID.randomUUID().toString(), body = "{\"order\":31,\"amount\":1500}";      // 결제 버튼을 누를 때 한 번 정해요
        for (int i = 1; i <= 4; i++) {
            if (a[0].equals("new")) key = UUID.randomUUID().toString();                          // 잘못된 방법: 보낼 때마다 새로
            try {
                var r = send(key, body);
                boolean again = r.statusCode() == 409 || r.statusCode() == 429 || r.statusCode() >= 500;
                System.out.println(i + "번째 시도: " + r.statusCode() + " " + r.body());
                if (!again) return;
            } catch (IOException e) { System.out.println(i + "번째 시도: 답이 없음"); }
            Thread.sleep(200L << (i - 1));                                                       // 0.2초, 0.4초, 0.8초
        }
        System.out.println("포기. 결제됐는지 모름");
    }
    static HttpResponse<String> send(String key, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080/payments")).timeout(Duration.ofMillis(100))
            .header("Content-Type", "application/json").header("Idempotency-Key", key).POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}

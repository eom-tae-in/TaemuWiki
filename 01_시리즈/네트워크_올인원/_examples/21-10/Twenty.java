import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 같은 결제를 스무 번 한꺼번에 보내요.  java Twenty.java /payments */
public class Twenty {
    public static void main(String[] a) throws Exception {
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(); var codes = new ConcurrentSkipListMap<String, Integer>(); String key = UUID.randomUUID().toString();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) pool.submit(() -> {
                var r = http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080" + a[0])).header("Content-Type", "application/json").header("Idempotency-Key", key)
                    .POST(HttpRequest.BodyPublishers.ofString("{\"order\":31,\"amount\":1500}")).build(), HttpResponse.BodyHandlers.ofString());
                return codes.merge(r.statusCode() + (r.headers().firstValue("Idempotent-Replayed").isPresent() ? " 저장한 답" : ""), 1, Integer::sum);
            });
        }
        System.out.print(a[0] + ": " + codes + ", ");
        System.out.print(http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080/count")).build(), HttpResponse.BodyHandlers.ofString()).body());
        http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080/count")).DELETE().build(), HttpResponse.BodyHandlers.discarding());
    }
}

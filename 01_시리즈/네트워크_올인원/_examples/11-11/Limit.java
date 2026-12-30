import java.net.*;
import java.net.http.*;
import java.time.Duration;

/** java Limit.java <이름> <다른 이름>    접속 제한 1초, 응답 제한 2초를 걸었는데 이름을 못 찾으면 얼마나 걸리는지 봐요 */
public class Limit {
    public static void main(String[] args) {
        time("HttpClient", () -> {
            var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
            var request = HttpRequest.newBuilder(URI.create("http://" + args[0] + "/"))
                .timeout(Duration.ofSeconds(2)).build();
            client.send(request, HttpResponse.BodyHandlers.discarding());
        });
        time("Socket", () -> new Socket().connect(new InetSocketAddress(args[1], 80), 1000));
    }

    interface Work { void run() throws Exception; }

    static void time(String name, Work work) {
        long start = System.nanoTime();
        String result = "됨";
        try { work.run(); } catch (Exception e) { result = e.getClass().getSimpleName(); }
        System.out.printf("%-10s %,6dms  %s%n", name, (System.nanoTime() - start) / 1_000_000, result);
    }
}

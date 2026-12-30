import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

/** java Who.java count <이름> <번>    새 연결을 여러 번 맺어 누가 답했는지 세요
 *  java Who.java watch <이름> <초>    1초마다 새 연결을 맺어 결과가 바뀔 때만 적어요 */
public class Who {
    public static void main(String[] args) throws Exception {
        boolean count = args[0].equals("count");
        var seen = new TreeMap<String, Integer>();
        String before = "";
        long start = System.nanoTime();
        int limit = Integer.parseInt(args[2]);
        for (int i = 0; i < limit; i++) {
            long now = (System.nanoTime() - start) / 1_000_000_000;
            if (!count && now >= limit) break;
            String who = ask(args[1]);
            seen.merge(who, 1, Integer::sum);
            if (!count) {
                if (!who.equals(before)) System.out.printf("%2d초  %s%n", now, who);
                before = who;
                Thread.sleep(1000);
            }
        }
        if (count) System.out.println(seen);
    }

    static String ask(String name) throws InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://" + name + "/")).timeout(Duration.ofSeconds(1)).build();
        try (var client = HttpClient.newHttpClient()) {          // 매번 새로 만들어 연결을 다시 쓰지 않아요
            return client.send(request, HttpResponse.BodyHandlers.ofString()).body().strip();
        } catch (java.io.IOException e) {
            return e.getClass().getSimpleName();
        }
    }
}

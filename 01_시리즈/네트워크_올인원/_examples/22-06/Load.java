import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 손님들. 앞 요청이 끝났는지와 상관없이 정한 빠르기로 와요.
 *  java Load.java http://rental:8080/ 초당요청 초 [기다리는ms] [줄간격초]  */
class Load {
    public static void main(String[] a) throws Exception {
        int rate = Integer.parseInt(a[1]), secs = Integer.parseInt(a[2]);
        int wait = a.length > 3 ? Integer.parseInt(a[3]) : 2000, every = a.length > 4 ? Integer.parseInt(a[4]) : 0;
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        var codes = new ConcurrentSkipListMap<Integer, Map<String, LongAdder>>(); var times = new ConcurrentLinkedQueue<Long>();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.nanoTime();
            for (int i = 0; i < rate * secs; i++) {
                long at = start + i * 1_000_000_000L / rate, left = at - System.nanoTime();
                if (left > 0) Thread.sleep(Duration.ofNanos(left));
                int row = every == 0 ? 0 : i / rate / every * every;
                pool.submit(() -> {
                    long t = System.nanoTime(); String r;
                    try {
                        var q = HttpRequest.newBuilder(URI.create(a[0])).timeout(Duration.ofMillis(wait)).header("X-Left-Ms", "" + wait);
                        int c = http.send(q.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
                        r = c == 200 ? "성공" : "" + c;
                    } catch (HttpTimeoutException e) { r = "못 기다림"; } catch (Exception e) { r = "연결 실패"; }
                    times.add((System.nanoTime() - t) / 1_000_000);
                    codes.computeIfAbsent(row, k -> new ConcurrentSkipListMap<>()).computeIfAbsent(r, k -> new LongAdder()).increment();
                });
            }
        }
        codes.forEach((s, m) -> System.out.println((every == 0 ? "" : String.format("%3d초  ", s)) + m));
        var t = new ArrayList<>(times); Collections.sort(t);
        System.out.println("중앙값 " + t.get(t.size() / 2) + "ms, 99번째 백분위 " + t.get(t.size() * 99 / 100) + "ms");
    }
}

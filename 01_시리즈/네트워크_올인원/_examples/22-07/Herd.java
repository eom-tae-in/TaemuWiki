import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 손님 200명이 같은 순간에 불러요. 될 때까지 다시 부르며, 쉬는 방법만 달라요.
 *  java Herd.java http://pay:8080/ 같은간격|두배씩|섞기 */
class Herd {
    static long rest(String how, int n) {                       // n번째 실패 뒤에 쉴 ms
        long twice = Math.min(3200, 100L << Math.min(n, 10));   // 100, 200, 400 … 3200까지
        return switch (how) {
            case "같은간격" -> 100;
            case "두배씩" -> twice;
            default -> ThreadLocalRandom.current().nextLong(twice);   // 0부터 그 사이의 아무 값
        };
    }
    public static void main(String[] a) throws Exception {
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        var tries = new AtomicInteger(); var when = new ConcurrentSkipListMap<Long, AtomicInteger>();
        long t0 = System.nanoTime();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 200; i++) pool.submit(() -> {
                for (int n = 0; ; n++) {
                    tries.incrementAndGet();
                    when.computeIfAbsent((System.nanoTime() - t0) / 100_000_000, k -> new AtomicInteger()).incrementAndGet();
                    int c = http.send(HttpRequest.newBuilder(URI.create(a[0])).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
                    if (c == 200) return null;
                    Thread.sleep(rest(a[1], n));
                }
            });
        }
        System.out.printf("%s: 모두 %d번 부름, %.1f초 걸림%n", a[1], tries.get(), (System.nanoTime() - t0) / 1e9);
        var line = new StringBuilder("  0.1초마다 온 수 ");
        for (long k = 0; k < 24; k++) line.append(when.containsKey(k) ? when.get(k).get() : 0).append(' ');
        System.out.println(line);
    }
}

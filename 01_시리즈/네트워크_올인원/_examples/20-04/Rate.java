import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;

/** 정한 빠르기로 요청을 보내고 서버마다의 수와 걸린 시간을 재요.  java Rate.java 초당_개수 초 "이름=주소"… */
class Rate {
    public static void main(String[] a) throws Exception {
        int rate = Integer.parseInt(a[0]), n = rate * Integer.parseInt(a[1]);
        for (int i = 2; i < a.length; i++) {
            String[] p = a[i].split("=", 2);
            var ask = HttpRequest.newBuilder(URI.create(p[1])).timeout(java.time.Duration.ofSeconds(20)).build();
            var who = new ConcurrentSkipListMap<String, LongAdder>(); var took = new ConcurrentLinkedQueue<Long>();
            try (var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(); var all = Executors.newVirtualThreadPerTaskExecutor()) {
                long start = System.nanoTime();
                for (int k = 0; k < n; k++) {
                    long at = start + k * 1_000_000_000L / rate;
                    while (System.nanoTime() < at) Thread.sleep(1);
                    all.submit(() -> {
                        var r = http.send(ask, HttpResponse.BodyHandlers.ofString());
                        who.computeIfAbsent(r.headers().firstValue("X-Web").orElse("없음 " + r.statusCode()), x -> new LongAdder()).increment();
                        return took.add((System.nanoTime() - at) / 1_000_000);
                    });
                }
            }
            var t = took.stream().sorted().toList();
            System.out.printf("%-10s %s  가운데값 %dms  99%% %dms%n", p[0], who, t.get(t.size() / 2), t.get(t.size() * 99 / 100));
        }
    }
}

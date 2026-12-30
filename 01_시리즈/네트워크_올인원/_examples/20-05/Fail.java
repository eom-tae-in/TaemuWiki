import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** 여러 주소에 1초에 50개씩 함께 보내며 실패를 적어요.  java Fail.java 초 "이름=주소"… */
class Fail {
    record One(long at, long took, String code) {}

    public static void main(String[] a) throws Exception {
        int n = Integer.parseInt(a[0]) * 50;
        try (var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(); var all = Executors.newVirtualThreadPerTaskExecutor()) {
            var senders = new ArrayList<Future<?>>();
            long start = System.nanoTime(); var seen = new LinkedHashMap<String, Queue<One>>();
            for (int i = 1; i < a.length; i++) {
                String[] p = a[i].split("=", 2); var mine = new ConcurrentLinkedQueue<One>(); seen.put(p[0], mine);
                var ask = HttpRequest.newBuilder(URI.create(p[1])).timeout(Duration.ofSeconds(8)).build();
                senders.add(all.submit(() -> {
                    for (int k = 0; k < n; k++) {
                        long at = start + k * 20_000_000L; while (System.nanoTime() < at) Thread.sleep(1);
                        all.submit(() -> {
                            String code; try { code = "" + http.send(ask, HttpResponse.BodyHandlers.discarding()).statusCode(); } catch (Exception e) { code = "끊김"; }
                            return mine.add(new One((at - start) / 1_000_000, (System.nanoTime() - at) / 1_000_000, code));
                        });
                    }
                    return 0;
                }));
            }
            for (var s : senders) s.get();
            all.shutdown(); all.awaitTermination(60, TimeUnit.SECONDS);
            seen.forEach((name, q) -> {
                var bad = q.stream().filter(o -> !o.code.equals("200")).sorted(Comparator.comparingLong(One::at)).toList(); var codes = new TreeMap<String, Integer>();
                bad.forEach(o -> codes.merge(o.code, 1, Integer::sum));
                System.out.printf("%-8s 실패 %3d/%d %s  처음 %s, 마지막 %s  가장 오래 기다림 %.1f초%n", name, bad.size(), n, codes, bad.isEmpty() ? "-" : bad.getFirst().at / 1e3 + "초", bad.isEmpty() ? "-" : bad.getLast().at / 1e3 + "초",
                        q.stream().mapToLong(One::took).max().orElse(0) / 1e3);
            });
        }
    }
}

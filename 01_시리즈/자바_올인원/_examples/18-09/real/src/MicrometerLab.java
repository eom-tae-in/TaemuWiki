import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.binder.jvm.JvmGcMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmMemoryMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmThreadMetrics;
import io.micrometer.core.instrument.binder.system.ProcessorMetrics;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 18-09 6절 — JmxLab ⑥에서 손으로 만든 /metrics를 Micrometer로 다시 만들기.
 *   mvn -q compile exec:exec
 */
public class MicrometerLab {
    static final ArrayDeque<byte[]> LIVE = new ArrayDeque<>();
    static volatile Object sink;

    /** 주문 처리 흉내: 쓰레기를 만들고 일부는 잠깐 붙잡는다. 100번에 한 번은 느리다. */
    static void process(int i) {
        for (int k = 0; k < 40; k++) sink = new byte[16 * 1024];
        LIVE.addLast(new byte[32 * 1024]);
        if (LIVE.size() > 1_000) LIVE.removeFirst();
        long end = System.nanoTime() + (i % 100 == 0 ? 20_000_000L : 200_000L);
        while (System.nanoTime() < end) Thread.onSpinWait();
    }

    public static void main(String[] args) throws Exception {
        var registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        new JvmMemoryMetrics().bindTo(registry);
        var gc = new JvmGcMetrics();                       // GC 알림을 구독하므로 끝날 때 닫는다
        gc.bindTo(registry);
        new JvmThreadMetrics().bindTo(registry);
        new ProcessorMetrics().bindTo(registry);
        Timer orders = Timer.builder("orders.process")
                .description("주문 처리 시간")
                .publishPercentileHistogram()
                .serviceLevelObjectives(Duration.ofMillis(1), Duration.ofMillis(10), Duration.ofMillis(50))
                .register(registry);

        for (int i = 0; i < 3_000; i++) { int n = i; orders.record(() -> process(n)); }

        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/metrics", ex -> {
            byte[] body = registry.scrape().getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "text/plain; version=0.0.4; charset=utf-8");
            ex.sendResponseHeaders(200, body.length);
            try (var out = ex.getResponseBody()) { out.write(body); }
        });
        server.start();
        String text;
        try (var client = HttpClient.newHttpClient()) {
            text = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/metrics")).build(),
                    HttpResponse.BodyHandlers.ofString()).body();
        }
        server.stop(0);

        List<String> lines = text.lines().toList();
        System.out.printf("GET /metrics → %d줄, %,d B%n", lines.size(), text.getBytes(StandardCharsets.UTF_8).length);
        System.out.println("지표 이름: " + lines.stream().filter(l -> l.startsWith("# TYPE")).map(l -> l.split(" ")[2])
                .collect(Collectors.groupingBy(n -> n.split("_")[0] + "_" + n.split("_")[1], TreeMap::new, Collectors.counting())));
        for (String want : List.of("jvm_memory_used_bytes{", "jvm_gc_pause_seconds", "jvm_gc_live_data", "jvm_gc_memory_allocated", "jvm_threads_states_threads{", "process_cpu_usage", "orders_process_seconds_count", "orders_process_seconds_sum"))
            lines.stream().filter(l -> l.startsWith(want)).forEach(System.out::println);
        long buckets = lines.stream().filter(l -> l.startsWith("orders_process_seconds_bucket")).count();
        System.out.println("orders_process_seconds_bucket 줄 " + buckets + "개, 그중:");
        lines.stream().filter(l -> l.matches("orders_process_seconds_bucket\\{le=\"(0\\.001|0\\.01|0\\.05|\\+Inf)\"}.*")).forEach(System.out::println);
        System.gc();                                       // 전체 GC가 한 번 돌아야 live.data.size가 채워진다
        Thread.sleep(500);                                 // GC 알림은 다른 스레드가 조금 뒤에 전달
        System.out.println("System.gc() 뒤:");
        registry.scrape().lines().filter(l -> l.startsWith("jvm_gc_live_data") || l.contains("end of major GC")).forEach(System.out::println);
        System.out.printf("코드에서 읽기: %d건, 평균 %.2f ms, 최대 %.1f ms%n", orders.count(), orders.mean(TimeUnit.MILLISECONDS), orders.max(TimeUnit.MILLISECONDS));
        gc.close();
    }
}

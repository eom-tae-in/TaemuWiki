package lab;

import java.util.*;
import java.util.concurrent.*;
import org.apache.hc.client5.http.config.*;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** 연결 풀이 하는 일과 막히는 모습.  java -jar app.jar many|wait|leak|stale */
@SpringBootApplication
public class App implements CommandLineRunner {
    @Autowired RestClient.Builder rest;

    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Override public void run(String... args) throws Exception {
        Desk.open(); var boot = rest.baseUrl("http://127.0.0.1:8081").build();
        switch (args[0]) {
            case "many" -> {                                                                        // 한 상대에게 1초짜리 20개를 함께 부탁해요
                Desk.reset(); long t = System.nanoTime();
                all(20, i -> boot.get().uri("/slow").retrieve().body(String.class));
                System.out.printf("모두 %,dms, 연결은 많아야 %d개%n", ms(t), Desk.most.get());
            }
            case "wait" -> {                                                                        // 풀 5개, 풀에서 500ms까지만 기다려요
                var small = small(); var end = new ConcurrentSkipListMap<Integer, String>();
                all(8, i -> { Thread.sleep(i * 10); long t = System.nanoTime(); try { small.get().uri("/slow").retrieve().body(String.class); end.put(i, "%,5dms 성공".formatted(ms(t))); } catch (Exception e) { end.put(i, "%,5dms %s".formatted(ms(t), root(e))); } return null; });
                end.forEach((i, s) -> System.out.println("부탁 " + (i + 1) + "  " + s));
            }
            case "leak" -> {                                                                        // 답을 닫지 않아요
                var small = small();
                for (int i = 1; i <= 6; i++) { long t = System.nanoTime(); try { small.get().uri("/quick").exchange((q, a) -> a.getStatusCode(), false); System.out.printf("부탁 %d  %,5dms 성공%n", i, ms(t)); } catch (Exception e) { System.out.printf("부탁 %d  %,5dms %s%n", i, ms(t), root(e)); } }
            }
            case "stale" -> {                                                                       // 풀의 연결이 이미 끊기는 중이었어요
                Desk.rude = true;
                for (String m : List.of("GET", "POST")) {
                    boot.get().uri("/first").retrieve().body(String.class); Desk.got.set(0); String end;
                    try { end = (m.equals("GET") ? boot.get().uri("/again").retrieve() : boot.post().uri("/pay").body("won=1000").retrieve()).body(String.class).strip(); } catch (Exception e) { end = root(e); }
                    System.out.printf("%-4s  결과: %s, 상대가 받은 횟수 %d%n", m, end, Desk.got.get());
                }
            }
        }
        System.exit(0);
    }
    static RestClient small() {
        var pool = PoolingHttpClientConnectionManagerBuilder.create().setMaxConnPerRoute(5).setMaxConnTotal(5).build();
        var http = HttpClients.custom().setConnectionManager(pool).setDefaultRequestConfig(RequestConfig.custom().setConnectionRequestTimeout(Timeout.ofMilliseconds(500)).build()).build();
        return RestClient.builder().baseUrl("http://127.0.0.1:8081").requestFactory(new HttpComponentsClientHttpRequestFactory(http)).build();
    }
    interface Job { Object run(int i) throws Exception; }
    static void all(int n, Job job) { try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { for (int i = 0; i < n; i++) { int me = i; ex.submit(() -> job.run(me)); } } }
    static long ms(long t) { return (System.nanoTime() - t) / 1_000_000; }
    static String root(Throwable e) { while (e.getCause() != null) e = e.getCause(); return e.getClass().getSimpleName() + ": " + e.getMessage(); }
}

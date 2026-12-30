package lab;

import java.time.Duration;
import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;

/** 연결 300ms, 읽기 500ms로 정하고 느린 서버들을 불러요.  java -jar app.jar [slow|tls|deadline|again|none] */
@SpringBootApplication
public class App implements CommandLineRunner {
    @Autowired RestClient.Builder builder;
    @Autowired WebClient.Builder webBuilder;
    RestClient rest;

    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Override public void run(String... args) throws Exception {
        Desk.open();
        rest = builder.build();
        switch (args[0]) {
            case "slow" -> {
                show("연결이 안 맺어짐", 4, () -> get(Desk.FULL));
                show("TLS 인사에 답이 없음", 4, () -> rest.get().uri("https://127.0.0.1:" + Desk.DEAF).retrieve().body(String.class));
                show("2초 뒤에 답함", 4, () -> get(Desk.LATE));
                show("0.3초마다 한 글자", 4, () -> get(Desk.DRIP));
                show("20MB를 안 읽어 줌", 4, () -> post(Desk.DEAF, new byte[20_000_000]));
            }
            case "tls" -> show("TLS 인사에 답이 없음", 15, () -> rest.get().uri("https://127.0.0.1:" + Desk.DEAF).retrieve().body(String.class));
            case "deadline" -> {
                show("RestClient, 전체 1초", 4, () -> within(1_000, () -> get(Desk.DRIP)));
                show("WebClient, 전체 1초", 4, () -> webBuilder.build().get().uri("http://127.0.0.1:" + Desk.DRIP)
                        .retrieve().bodyToMono(String.class).timeout(Duration.ofSeconds(1)).block());
            }
            case "again" -> {
                for (int i = 1; i <= 3; i++) show("결제 " + i + "번째 시도", 4, () -> post(Desk.PAY, new byte[10]));
                Thread.sleep(1_000);
                System.out.println("서버가 끝낸 결제: " + Desk.paid + "건");
            }
            case "none" -> { Desk.late = 12_000; show("12초 뒤에 답함", 15, () -> get(Desk.LATE)); }
        }
        System.exit(0);
    }

    Object get(int port) { return rest.get().uri("http://127.0.0.1:" + port).retrieve().body(String.class); }

    Object post(int port, byte[] body) { return rest.post().uri("http://127.0.0.1:" + port).body(body).retrieve().body(String.class); }

    /** 전체 시간을 밖에서 재다가 끊어요. */
    static Object within(long ms, Callable<Object> job) throws Exception {
        var f = Desk.staff.submit(job);
        try { return f.get(ms, TimeUnit.MILLISECONDS); }
        finally { f.cancel(true); }
    }

    static void show(String name, int watch, Callable<Object> job) throws Exception {
        long t = System.nanoTime();
        String end;
        try { end = "성공 " + Desk.staff.submit(job).get(watch, TimeUnit.SECONDS); }
        catch (TimeoutException e) { end = "아직도 기다림(지켜보기를 그만둠)"; }
        catch (ExecutionException e) { end = root(e).getClass().getSimpleName(); }
        System.out.printf("%,6dms  %s: %s%n", (System.nanoTime() - t) / 1_000_000, name, end);
    }

    static Throwable root(Throwable t) { return t.getCause() == null ? t : root(t.getCause()); }
}

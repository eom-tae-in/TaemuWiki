package ch37;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 날씨 회사가 2초째부터 4초 동안 느려져요(20ms → 3초). 우리 서버의 작업 스레드는 20개, 요청은 초당 50번이에요. */
public class Breaker {
    static final HttpClient http = HttpClient.newHttpClient(); static URI weather; static volatile long delay = 20;
    static final AtomicInteger asked = new AtomicInteger();
    static String ask() throws Exception {
        asked.incrementAndGet();
        var r = http.send(HttpRequest.newBuilder(weather).timeout(Duration.ofMillis(1000)).build(), HttpResponse.BodyHandlers.discarding());
        if (r.statusCode() != 204) throw new IllegalStateException(); return "맑음";
    }
    // #region config
    static CircuitBreaker breaker() {
        return CircuitBreaker.of("weather", CircuitBreakerConfig.custom()
            .slidingWindowSize(20).minimumNumberOfCalls(10)   // 최근 20번을 보고
            .failureRateThreshold(50)                         // 절반이 실패하거나
            .slowCallDurationThreshold(Duration.ofMillis(300))
            .slowCallRateThreshold(50)
            .waitDurationInOpenState(Duration.ofSeconds(1))   // 1초 동안 묻지 않고
            .permittedNumberOfCallsInHalfOpenState(3)         // 세 번만 시험해 봐요
            .build());
    }
    // #endregion
    static void run(String name, CircuitBreaker cb) throws Exception {
        asked.set(0); delay = 20; var took = Collections.synchronizedList(new ArrayList<Double>()); var good = new AtomicInteger(); var plain = new AtomicInteger(); var full = new AtomicInteger();
        var moves = Collections.synchronizedList(new ArrayList<String>()); long t0 = System.nanoTime();
        if (cb != null) cb.getEventPublisher().onStateTransition(e -> moves.add("%.1f초 %s".formatted((System.nanoTime() - t0) / 1e9, switch (e.getStateTransition().getToState()) { case OPEN -> "끊음"; case HALF_OPEN -> "시험"; case CLOSED -> "다시 이음"; default -> "?"; })));
        var workers = new ThreadPoolExecutor(20, 20, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(20));
        try (var clock = Executors.newScheduledThreadPool(1)) {
            clock.schedule(() -> delay = 3000, 2, TimeUnit.SECONDS); clock.schedule(() -> delay = 20, 6, TimeUnit.SECONDS);
            for (int i = 0; i < 450; i++) {
                long due = t0 + i * 20_000_000L; Thread.sleep(Math.max(0, (due - System.nanoTime()) / 1_000_000));
                try { workers.execute(() -> {
                    // #region use
                    try {
                        if (cb == null) ask(); else cb.executeCallable(Breaker::ask);
                        good.incrementAndGet();
                    } catch (Exception e) {                   // 끊겨 있으면 바로 여기로 와요
                        plain.incrementAndGet();              // 날씨 없이 첫 화면을 보여 줘요
                    }
                    // #endregion
                    took.add((System.nanoTime() - due) / 1e6);
                }); } catch (RejectedExecutionException e) { full.incrementAndGet(); }
            }
            workers.shutdown(); workers.awaitTermination(10, TimeUnit.SECONDS);
        }
        say("[%s]", name); say("  날씨까지 %d, 날씨 없이 %d, 자리가 없어 거절 %d", good.get(), plain.get(), full.get());
        say("  답한 시간 p50 %.0fms, p99 %,.0fms, 날씨 회사에 물은 횟수 %d", percentile(took, 50), percentile(took, 99), asked.get());
        if (cb != null) say("  %s", String.join(" → ", moves));
    }
    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 1024); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> { try (x) { Thread.sleep(delay); x.sendResponseHeaders(204, -1); } catch (InterruptedException e) { throw new java.io.IOException(e); } });
        s.start(); weather = URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/"); for (int i = 0; i < 20; i++) ask();
        run("1초 타임아웃만", null); run("회로 차단기도", breaker()); System.exit(0);
    }
}

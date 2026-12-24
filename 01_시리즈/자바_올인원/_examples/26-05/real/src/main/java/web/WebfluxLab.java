package web;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.util.context.Context;

/** 26-05 ④~⑦ 진짜 Reactor · WebFlux(Netty): mvn -q compile exec:exec */
public class WebfluxLab {
    record Receipt(String id, int total) { static Receipt soldOut(String id) { return new Receipt(id, -1); } }
    static class StockException extends RuntimeException { StockException(String m) { super(m); } }

    @SpringBootApplication
    public static class App { }

    @RestController
    public static class CheckoutController {
        static final Set<String> THREADS = new ConcurrentSkipListSet<>();

        Mono<Integer> stock(String id) { return id.equals("sold-out") ? Mono.<Integer>error(new StockException("품절")).delaySubscription(Duration.ofMillis(30)) : Mono.just(1000).delayElement(Duration.ofMillis(30)); }
        Mono<Integer> price(String id) { return Mono.just(200).delayElement(Duration.ofMillis(id.equals("slow") ? 5000 : 30)); }
        Mono<Integer> coupon(String id) { return Mono.just(-100).delayElement(Duration.ofMillis(30)); }

        @GetMapping("/checkout/{id}")                                           // 본문의 코드
        Mono<Receipt> checkout(@PathVariable String id) {
            THREADS.add(Thread.currentThread().getName());
            return Mono.zip(stock(id), price(id), coupon(id))                   // 세 호출을 동시에
                    .map(t -> new Receipt(id, t.getT1() + t.getT2() + t.getT3()))
                    .timeout(Duration.ofSeconds(1))
                    .onErrorResume(StockException.class, e -> Mono.just(Receipt.soldOut(id)));
        }

        @GetMapping("/ping") Mono<String> ping() { return Mono.just("pong"); }
        @GetMapping("/blocking") Mono<String> blocking() { return Mono.fromCallable(CheckoutController::jdbcLike); }                                                 // ✗ 이벤트 루프에서 블로킹
        @GetMapping("/isolated") Mono<String> isolated() { return Mono.fromCallable(CheckoutController::jdbcLike).subscribeOn(Schedulers.boundedElastic()); }        // 별도 스레드로 격리

        static String jdbcLike() throws InterruptedException { THREADS.add(Thread.currentThread().getName().replaceAll("\\d+$", "N")); Thread.sleep(100); return "row"; }
    }

    static int port;
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    public static void main(String[] args) throws Exception {
        backpressure();
        assembly();
        var ctx = SpringApplication.run(App.class, args);
        port = Integer.parseInt(ctx.getEnvironment().getProperty("local.server.port"));
        checkout();
        eventLoop();
        System.exit(0);
    }

    // ④ ------------------------------------------------------------------
    static void backpressure() throws Exception {
        System.out.println("④ Reactor의 배압 연산자 — 1ms마다 하나씩 쏟아지는 뜨거운 소스 500개, 소비자는 항목마다 5ms");
        run("아무것도 안 함              ", f -> f);
        run("onBackpressureDrop()       ", f -> f.onBackpressureDrop(x -> DROPPED.incrementAndGet()));
        run("onBackpressureLatest()     ", f -> f.onBackpressureLatest());
        run("onBackpressureBuffer(50)   ", f -> f.onBackpressureBuffer(50));
        List<Long> asked = new ArrayList<>();
        Flux.range(1, 100).doOnRequest(asked::add).limitRate(10).blockLast();
        System.out.println("  차가운 소스 + limitRate(10) → 위로 올라간 request(n) " + asked.subList(0, 5) + " … 모두 " + asked.size() + "번");
    }

    static final AtomicInteger DROPPED = new AtomicInteger();

    static void run(String name, java.util.function.UnaryOperator<Flux<Long>> op) throws Exception {
        DROPPED.set(0);
        List<Long> got = new ArrayList<>();
        String[] end = {"정상 종료"};
        CountDownLatch done = new CountDownLatch(1);
        Flux<Long> hot = Flux.interval(Duration.ofMillis(1)).take(500);
        op.apply(hot).publishOn(Schedulers.single(), 8).subscribe(x -> { sleep(5); got.add(x); }, e -> { end[0] = e.getClass().getSimpleName() + ": " + e.getMessage(); done.countDown(); }, done::countDown);
        done.await(20, TimeUnit.SECONDS);
        System.out.println("  " + name + " → 처리 " + got.size() + "개, 마지막 값 " + (got.isEmpty() ? "없음" : got.getLast()) + ", 버림 처리기 " + DROPPED + "번 | " + end[0]);
    }

    // ⑤ ------------------------------------------------------------------
    static void assembly() {
        System.out.println("\n⑤ 조립과 구독, 스택 트레이스, Context");
        AtomicInteger calls = new AtomicInteger();
        Mono<Integer> mono = Mono.fromSupplier(calls::incrementAndGet).map(x -> x * 10);
        int before = calls.get();
        mono.block();
        mono.block();
        System.out.println("  구독 전 실행 " + before + "번, 두 번 구독 뒤 실행 " + calls + "번 | cache()를 붙이면 " + cached() + "번");
        System.out.println("  그냥 실패         → 우리 메서드 " + frames(reserveStock()));
        System.out.println("  checkpoint(\"재고\") → " + suppressed(reserveStock().checkpoint("재고 확인")));
        System.out.println("  Context 읽기      → " + Mono.deferContextual(c -> Mono.just("요청 " + c.get("id") + " / " + Thread.currentThread().getName().replaceAll("-\\d+$", "")))
                .subscribeOn(Schedulers.boundedElastic()).contextWrite(Context.of("id", "A-17")).block());
        ThreadLocal<String> tl = new ThreadLocal<>();
        tl.set("A-17");
        System.out.println("  ThreadLocal 읽기  → " + Mono.fromSupplier(() -> "요청 " + tl.get()).subscribeOn(Schedulers.boundedElastic()).block());
    }

    static int cached() { AtomicInteger n = new AtomicInteger(); var m = Mono.fromSupplier(n::incrementAndGet).cache(); m.block(); m.block(); return n.get(); }
    static Mono<String> reserveStock() { return Mono.delay(Duration.ofMillis(5)).map(x -> { throw new StockException("품절"); }); }
    static List<String> frames(Mono<?> m) {
        try { m.block(); return List.of(); }
        catch (StockException e) { return Arrays.stream(e.getStackTrace()).filter(f -> f.getClassName().startsWith("web.WebfluxLab")).map(StackTraceElement::getMethodName).toList(); }
    }
    static String suppressed(Mono<?> m) {
        try { m.block(); return ""; }
        catch (StockException e) { return Arrays.stream(e.getSuppressed()).flatMap(s -> s.getMessage().lines()).filter(l -> l.contains("checkpoint")).map(String::strip).findFirst().orElse("없음"); }
    }

    // ⑥ ------------------------------------------------------------------
    static void checkout() throws Exception {
        System.out.println("\n⑥ 본문의 WebFlux 컨트롤러 — 세 서비스 각 30ms, CPU " + Runtime.getRuntime().availableProcessors() + "개");
        load("/checkout/1", 50);                                                 // 예열
        CheckoutController.THREADS.clear();
        System.out.println("  /checkout/1        → " + get("/checkout/1"));
        System.out.println("  /checkout/sold-out → " + get("/checkout/sold-out") + "  ← onErrorResume");
        System.out.println("  /checkout/slow     → " + get("/checkout/slow").substring(0, 3) + "  ← timeout(1초)은 났지만, onErrorResume은 StockException만 받아서 500");
        System.out.println("  동시에 300번       → " + load("/checkout/1", 300) + " | 요청을 받은 스레드 " + CheckoutController.THREADS);
    }

    // ⑦ ------------------------------------------------------------------
    static void eventLoop() throws Exception {
        System.out.println("\n⑦ 이벤트 루프를 막으면 — 100ms 블로킹 요청 100개가 도는 동안 상관없는 /ping");
        load("/ping", 100);
        for (String path : new String[] {"/blocking", "/isolated"}) {
            CheckoutController.THREADS.clear();
            String[] slow = new String[1];
            Thread t = Thread.ofVirtual().start(() -> { try { slow[0] = load(path, 100); } catch (Exception e) { slow[0] = e.toString(); } });
            Thread.sleep(150);
            String ping = load("/ping", 20);
            t.join();
            System.out.println("  " + path + " 100개 → " + slow[0] + " | 그동안 /ping 20개 → " + ping + " | 블로킹이 돈 스레드 " + CheckoutController.THREADS);
        }
    }

    static String get(String path) throws Exception {
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(), HttpResponse.BodyHandlers.ofString());
        return r.statusCode() + " " + r.body();
    }

    static String load(String path, int n) throws Exception {
        TreeMap<Integer, Integer> codes = new TreeMap<>();
        List<Long> ms = new ArrayList<>();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> fs = new ArrayList<>();
            for (int i = 0; i < n; i++) fs.add(ex.submit(() -> {
                long t = System.nanoTime();
                int code = HTTP.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(), HttpResponse.BodyHandlers.ofString()).statusCode();
                synchronized (ms) { codes.merge(code, 1, Integer::sum); ms.add((System.nanoTime() - t) / 1_000_000); }
                return null;
            }));
            for (Future<?> f : fs) f.get();
        }
        ms.sort(null);
        return codes + " 응답 " + ms.getFirst() + "~" + ms.getLast() + "ms(가운데 " + ms.get(ms.size() / 2) + "ms)";
    }

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}

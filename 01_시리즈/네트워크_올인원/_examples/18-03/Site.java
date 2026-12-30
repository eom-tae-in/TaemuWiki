import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.netty.http.server.HttpServer;
import java.time.Duration;

/** Reactor Netty로 만든 HTTP 서버. WebFlux가 이 위에서 돌아요.  Site.java */
class Site {
    static String me() { return Thread.currentThread().getName(); }
    static String db() { try { Thread.sleep(100); } catch (InterruptedException e) { } return "bike-12, 읽은 스레드 " + me() + "\n"; }   // 막히는 조회

    public static void main(String[] args) {
        HttpServer.create().port(8080).route(r -> r
            .get("/hi", (q, a) -> a.sendString(Mono.fromSupplier(() -> "스레드 " + me() + "\n")))
            .get("/block", (q, a) -> a.sendString(Mono.fromSupplier(() -> { try { return Mono.delay(Duration.ofMillis(100)).block() + "\n"; } catch (IllegalStateException e) { return e.getMessage() + "\n"; } })))
            .get("/bike", (q, a) -> a.sendString(Mono.fromCallable(Site::db).subscribeOn(Schedulers.boundedElastic())))
        ).bindNow().onDispose().block();
    }
}

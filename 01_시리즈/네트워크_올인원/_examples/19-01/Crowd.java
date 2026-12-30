import java.net.URI;
import java.net.http.*;
import java.util.concurrent.*;

/** 손님 300명이 소식을 기다리는 동안 다른 손님의 /hello가 얼마나 걸리는지 재요. java Crowd.java /news/hold */
class Crowd {
    public static void main(String[] a) throws Exception {
        try (var pool = Executors.newVirtualThreadPerTaskExecutor(); var http = HttpClient.newBuilder().executor(pool).build()) {
            for (int i = 0; i < 300; i++) http.sendAsync(ask(a[0] + "?after=1000"), HttpResponse.BodyHandlers.ofString());
            Thread.sleep(3000);
            var held = new ProcessBuilder("sh", "-c", "jstack $(ss -ltnpH 'sport = :8080' | grep -o 'pid=[0-9]*' | cut -d= -f2) | grep -c 'lab.App.hold('").start();
            System.out.print("기다리느라 붙잡힌 스레드 " + new String(held.getInputStream().readAllBytes()).trim() + "개, ");
            long t = System.nanoTime();
            http.send(ask("/hello"), HttpResponse.BodyHandlers.ofString());
            System.out.printf("/hello %,dms%n", (System.nanoTime() - t) / 1_000_000);
            Runtime.getRuntime().halt(0);
        }
    }
    static HttpRequest ask(String path) { return HttpRequest.newBuilder(URI.create("http://localhost:8080" + path)).version(HttpClient.Version.HTTP_1_1).build(); }
}

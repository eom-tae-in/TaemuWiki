import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.*;

/** 자전거 20대를 보여 주는 화면. 같은 일을 부르는 모양만 바꿔서 해요.  java Home.java ways | tail | same */
public class Home {
    static final String BIKES = "http://api.example.com:8080/bikes";
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    interface Work { void run() throws Exception; }

    public static void main(String[] a) throws Exception { switch (a[0]) { case "ways" -> ways(); case "tail" -> tail(); case "same" -> same(); } }

    /** 네 가지 모양. 한 번 부르는 값과 묶는 값을 견줘요 */
    static void ways() throws Exception {
        time("하나씩, 연결도 새로 ", () -> { for (int i = 1; i <= 20; i++) fresh(i); });
        time("하나씩, 연결은 이어서", () -> { for (int i = 1; i <= 20; i++) get("/" + i); });
        time("스무 개를 동시에     ", () -> together(20));
        time("한 번에 묶어서       ", () -> get("?ids=" + IntStream.rangeClosed(1, 20).mapToObj(String::valueOf).collect(Collectors.joining(","))));
    }
    static void time(String name, Work work) throws Exception {                                     // 다섯 번 재서 가운데 값
        var took = new ArrayList<Long>(); work.run(); get("/1"); http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080/calls")).build(), HttpResponse.BodyHandlers.ofString());
        for (int i = 0; i < 5; i++) { long t = System.nanoTime(); work.run(); took.add((System.nanoTime() - t) / 1_000_000); }
        Collections.sort(took); int calls = Integer.parseInt(http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080/calls")).build(), HttpResponse.BodyHandlers.ofString()).body()) / 5;
        System.out.printf("%s  %4dms, 호출 %d번%n", name, took.get(2), calls);
    }
    static void together(int n) { CompletableFuture.allOf(IntStream.rangeClosed(1, n).mapToObj(i -> http.sendAsync(ask("/" + i), HttpResponse.BodyHandlers.ofString())).toArray(CompletableFuture[]::new)).join(); }

    /** 답 100개 중 하나가 느릴 때, 화면은 몇이나 느려지나 */
    static void tail() throws Exception {
        together(20);
        for (int n : new int[]{1, 5, 20}) { int late = 0;
            for (int s = 0; s < 1000; s++) { long t = System.nanoTime(); together(n); if (System.nanoTime() - t > 60_000_000) late++; }
            System.out.printf("한 화면에 %2d번: 화면 1000개 중 %d개가 느림 (계산 %.0f개)%n", n, late, 1000 * (1 - Math.pow(0.99, n))); }
    }

    /** 같은 자전거를 100명이 한꺼번에 봐요. 가는 중인 호출이 있으면 그 답을 함께 써요 */
    static void same() throws Exception {
        for (boolean share : new boolean[]{false, true}) {
            http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080/calls")).build(), HttpResponse.BodyHandlers.ofString());
            var flying = new ConcurrentHashMap<Integer, CompletableFuture<String>>();
            try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < 100; i++) pool.submit(() -> share ? shared(flying, 7).join() : get("/7")); }
            System.out.println((share ? "가는 중인 답을 함께 쓰기" : "저마다 부르기          ") + "  호출 " + http.send(HttpRequest.newBuilder(URI.create("http://api.example.com:8080/calls")).build(), HttpResponse.BodyHandlers.ofString()).body() + "번");
        }
    }
    static CompletableFuture<String> shared(ConcurrentHashMap<Integer, CompletableFuture<String>> flying, int id) {
        var mine = new CompletableFuture<String>(); var first = flying.putIfAbsent(id, mine);
        if (first != null) return first;                                                             // 누가 이미 부르고 있어요
        try { mine.complete(get("/" + id)); } catch (Exception e) { mine.completeExceptionally(e); } finally { flying.remove(id, mine); }
        return mine;
    }

    static HttpRequest ask(String path) { return HttpRequest.newBuilder(URI.create(BIKES + path)).build(); }
    static String get(String path) throws Exception { return http.send(ask(path), HttpResponse.BodyHandlers.ofString()).body(); }
    static void fresh(int id) throws Exception {
        var c = (HttpURLConnection) URI.create(BIKES + "/" + id).toURL().openConnection(); c.setRequestProperty("Connection", "close");
        try (var in = c.getInputStream()) { in.readAllBytes(); } finally { c.disconnect(); }
    }
}

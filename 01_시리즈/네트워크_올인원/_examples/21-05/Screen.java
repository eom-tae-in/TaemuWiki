import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/** 화면 하나: "mina가 최근에 탄 자전거 다섯 대가 지금 어디 있나". REST로 모으는 것과 GraphQL로 한 번에 묻는 것을 견줘요. */
public class Screen {
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).executor(Executors.newVirtualThreadPerTaskExecutor()).build();
    static final String API = "http://api.example.com:8080";
    static int calls, bytes;

    static String get(String path) throws Exception { return ask(HttpRequest.newBuilder(URI.create(API + path)).build()); }
    static String post(String path, String body) throws Exception {
        return ask(HttpRequest.newBuilder(URI.create(API + path)).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }
    static String ask(HttpRequest r) throws Exception { var s = http.send(r, HttpResponse.BodyHandlers.ofString()).body(); synchronized (http) { calls++; bytes += s.getBytes("UTF-8").length; } return s; }

    static void rest() throws Exception {
        get("/users/1");                                                                          // 이름
        var ids = Pattern.compile("\"bikeId\":(\\d+)").matcher(get("/users/1/rentals?last=5")).results().map(m -> m.group(1)).toList();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {                            // 자전거 다섯 대는 한꺼번에
            for (var f : ids.stream().map(id -> pool.submit(() -> get("/bikes/" + id))).toList()) f.get();
        }
    }
    static void graphql() throws Exception { post("/graphql", "{\"query\":\"{ user(id: 1) { name rentals(last: 5) { minutes bike { place battery } } } }\"}"); }

    public static void main(String[] a) throws Exception {
        rest(); graphql();                                                                        // 연결과 자바를 데워요
        for (int i = 0; i < 2; i++) {
            calls = bytes = 0; long t = System.nanoTime(); if (i == 0) rest(); else graphql();
            System.out.printf("%-8s 요청 %d번  답 %d바이트  %.0fms%n", i == 0 ? "REST" : "GraphQL", calls, bytes, (System.nanoTime() - t) / 1e6);
        }
    }
}

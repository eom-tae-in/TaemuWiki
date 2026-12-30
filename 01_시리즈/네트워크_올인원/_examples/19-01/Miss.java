import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 소식 1,000건을 잇달아 내보내고, 기다리던 손님이 몇 건을 받았는지 봐요. java Miss.java [번호 없이|번호로] */
class Miss {
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static String call(String method, String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:8080" + path)).method(method, HttpRequest.BodyPublishers.noBody()).build(),
                         HttpResponse.BodyHandlers.ofString()).body();
    }
    public static void main(String[] a) throws Exception {
        boolean number = a[0].equals("번호로");
        int first = Integer.parseInt(call("POST", "/news?text=ready").replaceAll("\\D", ""));
        var got = Collections.synchronizedList(new ArrayList<Integer>());
        Thread.startVirtualThread(() -> { try {
            for (int last = first; ; ) {
                String body = call("GET", number ? "/news/wait?after=" + last : "/news/next");
                last = Integer.parseInt(body.replaceAll(".*\"no\":(\\d+).*", "$1")); got.add(last - first);
            } } catch (Exception e) { } });
        Thread.sleep(500);
        for (int i = 1; i <= 1000; i++) call("POST", "/news?text=n" + i);
        Thread.sleep(1000);
        System.out.printf("%s 물은 손님이 받은 소식: %,d건%n", a[0], got.size());
        Runtime.getRuntime().halt(0);
    }
}

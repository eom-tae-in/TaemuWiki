import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.regex.*;

/** 목록을 열 쪽 넘겨 봐요. 한 쪽을 볼 때마다 새 대여가 셋 생기거나(add), 가장 새것 셋이 지워져요(remove).
 *    java Walk.java page|cursor add|remove */
public class Walk {
    static final HttpClient http = HttpClient.newHttpClient(); static final String API = "http://api.example.com:8080";
    static HttpResponse<String> send(String method, String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(API + path)).method(method, HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()); }

    public static void main(String[] a) throws Exception {
        boolean page = a[0].equals("page"); var seen = new ArrayList<Long>(); String path = page ? "/rentals?page=1" : "/rentals";
        for (int i = 1; i <= 10; i++) {
            var r = send("GET", path);
            Pattern.compile("\"id\":(\\d+)").matcher(r.body()).results().forEach(m -> seen.add(Long.parseLong(m.group(1))));
            path = page ? "/rentals?page=" + (i + 1) : r.headers().firstValue("Link").orElseThrow().replaceAll("<(.*)>.*", "$1");
            if (i < 10) send(a[1].equals("add") ? "POST" : "DELETE", "/rentals/new?n=3");
        }
        if (a[1].equals("add")) send("DELETE", "/rentals/new?n=27");                       // 더한 것은 치워요
        var unique = new TreeSet<>(seen); long missing = unique.last() - unique.first() + 1 - unique.size();
        System.out.printf("%s, 도중에 %s: %d건 받음, 겹친 것 %d건, 빠진 것 %d건%n", page ? "쪽 번호" : "이어 읽기", a[1].equals("add") ? "더함" : "지움", seen.size(), seen.size() - unique.size(), missing);
    }
}

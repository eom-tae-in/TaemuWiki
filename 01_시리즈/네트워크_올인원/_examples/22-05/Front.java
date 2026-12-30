import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.*;
import java.util.regex.*;

/** 화면이 부르는 문.  java Front.java shared|app|web 일손수
 *  shared는 앱과 관리 화면이 함께 쓰는 문, app과 web은 화면마다 하나씩 둔 문(BFF)이에요. */
class Front {
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    /** 뒤쪽 서비스를 부르고, 정한 시간 안에 못 받으면 null을 줘요 */
    static CompletableFuture<String> ask(String host, int ms) {
        var q = HttpRequest.newBuilder(URI.create("http://" + host + ":8080/7")).timeout(Duration.ofMillis(ms)).build();
        return http.sendAsync(q, HttpResponse.BodyHandlers.ofString()).thenApply(HttpResponse::body).exceptionally(e -> null);
    }
    static String field(String json, String name) {           // 실습용으로 간단히 뽑아요. 실제로는 JSON 도구를 써요
        Matcher m = Pattern.compile("\"" + name + "\":(\"[^\"]*\"|[^,}]*)").matcher(json); return m.find() ? m.group(1) : "null";
    }
    /** 웹의 자전거 화면: 모두 다 */
    static String web() {
        var bike = ask("bike", 1000); var pay = ask("pay", 1000); var reviews = ask("point", 200);   // 한꺼번에 불러요
        if (bike.join() == null || pay.join() == null) return null;                                   // 없으면 화면이 안 돼요
        return "{\"bike\":" + bike.join() + ",\"price\":" + pay.join() + ",\"reviews\":" + reviews.join() + "}";
    }
    /** 앱의 지도 위 말풍선: 네 칸이면 돼요 */
    static String app() {
        var bike = ask("bike", 1000); var pay = ask("pay", 1000);
        if (bike.join() == null || pay.join() == null) return null;
        return "{\"name\":" + field(bike.join(), "name") + ",\"battery\":" + field(bike.join(), "battery")
             + ",\"unlock\":" + field(pay.join(), "unlock") + ",\"perMinute\":" + field(pay.join(), "perMinute") + "}";
    }
    /** 관리 화면의 정산표 내려받기: 오래 걸려요 */
    static String export() { try { Thread.sleep(3000); } catch (InterruptedException e) { } return "\"정산표\""; }

    public static void main(String[] a) throws Exception {
        String kind = a[0];
        var s = HttpServer.create(new InetSocketAddress(8080), 1000);
        s.createContext("/", ex -> {
            String p = ex.getRequestURI().getPath();
            String r = p.equals("/export") && !kind.equals("app") ? export()
                     : kind.equals("app") ? app() : web();
            byte[] b = (r == null ? "뒤쪽이 답을 못 해요" : r).getBytes("UTF-8");
            ex.sendResponseHeaders(r == null ? 503 : 200, b.length); ex.getResponseBody().write(b); ex.close();
        });
        s.setExecutor(Executors.newFixedThreadPool(Integer.parseInt(a[1]))); s.start(); System.out.println(kind + " 켜짐");
    }
}

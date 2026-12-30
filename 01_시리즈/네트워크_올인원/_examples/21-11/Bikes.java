import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.*;

/** 자전거 서비스. 하나를 찾든 여럿을 찾든 DB 흉내로 2ms를 써요.  java Bikes.java [느린 답의 비율(%)] */
public class Bikes {
    static final AtomicInteger calls = new AtomicInteger();
    static double slow;

    public static void main(String[] a) throws Exception {
        slow = a.length > 0 ? Double.parseDouble(a[0]) / 100 : 0;
        System.setProperty("sun.net.httpserver.nodelay", "true");
        var web = HttpServer.create(new InetSocketAddress(8080), 1024); web.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        web.createContext("/calls", x -> say(x, 200, calls.getAndSet(0) + ""));                                   // 지금까지 몇 번 불렸나 (읽으면 0으로)
        web.createContext("/bikes", x -> {
            calls.incrementAndGet(); rest(2); String path = x.getRequestURI().getPath(), q = x.getRequestURI().getQuery();
            if (q != null) { say(x, 200, many(q.substring(4).split(","))); return; }                                // /bikes?ids=1,2,3
            if (Math.random() < slow) rest(100);                                                                  // 가끔 느린 답
            int id = Integer.parseInt(path.substring(7)); say(x, id > 1000 ? 404 : 200, id > 1000 ? "{}" : one(id));
        });
        web.start(); System.out.println("자전거 서비스 8080");
    }
    static String many(String[] ids) {                                                                            // 찾은 것과 못 찾은 것을 나눠 답해요
        var all = Arrays.stream(ids).map(Integer::valueOf).collect(Collectors.partitioningBy(i -> i <= 1000));
        return "{\"bikes\":[" + all.get(true).stream().map(Bikes::one).collect(Collectors.joining(",")) + "],\"missing\":" + all.get(false) + "}";
    }
    static String one(int id) { return "{\"id\":" + id + ",\"name\":\"따릉이 " + id + "\",\"price\":1500}"; }
    static void rest(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }
    static void say(HttpExchange x, int code, String body) throws java.io.IOException {
        byte[] b = body.getBytes("UTF-8"); x.getResponseHeaders().set("Content-Type", "application/json"); x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b); x.close(); }
}

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.*;

/** 꺼진 휴대폰의 푸시를 맡아 두는 작은 푸시 서비스(RFC 8030의 TTL, Topic, 410).  java Post.java */
public class Post {
    record Kept(String topic, String text, long until) {}
    static final Map<String, List<Kept>> box = new HashMap<>();              // 기기마다 맡아 둔 것
    static final Set<String> online = new HashSet<>();

    static synchronized int take(String device, String topic, String text, int ttl, List<String> screen) {
        if (!box.containsKey(device)) return 410;                            // 앱을 지운 기기
        if (online.contains(device)) { screen.add(text); return 201; }
        if (ttl == 0) return 201;                                            // 지금 없으면 버려요. 그래도 답은 201
        if (topic != null) box.get(device).removeIf(k -> topic.equals(k.topic));   // 같은 주제는 새것으로 바꿔요
        box.get(device).add(new Kept(topic, text, System.currentTimeMillis() + ttl * 1000L)); return 201;
    }
    static synchronized List<String> wake(String device) {
        online.add(device); var out = box.get(device).stream().filter(k -> k.until > System.currentTimeMillis()).map(Kept::text).toList();
        box.get(device).clear(); return out;
    }

    public static void main(String[] a) throws Exception {
        List<String> screen = new ArrayList<>();
        var server = HttpServer.create(new InetSocketAddress("localhost", 8070), 0);
        server.createContext("/push/", x -> {
            var h = x.getRequestHeaders(); String text = new String(x.getRequestBody().readAllBytes());
            int code = h.containsKey("TTL") ? take(x.getRequestURI().getPath().substring(6), h.getFirst("Topic"), text, Integer.parseInt(h.getFirst("TTL")), screen) : 400;
            x.sendResponseHeaders(code, -1); x.close(); });
        server.start();
        for (String how : List.of("Topic 없이", "Topic: order-123", "TTL: 0", "TTL: 1")) {
            box.put("phone", new ArrayList<>()); online.clear(); List<Integer> codes = new ArrayList<>();
            for (String text : List.of("결제 완료", "배송 출발", "배송 완료")) codes.add(send("phone", how.startsWith("TTL") ? how.substring(5) : "3600", how.startsWith("Topic:") ? "order-123" : null, text));
            Thread.sleep(1500); System.out.printf("%-20s 서버가 받은 답 %s, 켜졌을 때 받은 것 %s%n", how, codes, wake("phone"));
        }
        System.out.println("앱을 지운 기기: " + send("gone", "3600", null, "배송 완료") + ", TTL을 안 적음: " + send("phone", null, null, "배송 완료"));
        server.stop(0);
    }
    static int send(String device, String ttl, String topic, String text) throws Exception {
        var r = HttpRequest.newBuilder(URI.create("http://localhost:8070/push/" + device)).POST(HttpRequest.BodyPublishers.ofString(text));
        if (ttl != null) r.header("TTL", ttl); if (topic != null) r.header("Topic", topic);
        return HttpClient.newHttpClient().send(r.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}

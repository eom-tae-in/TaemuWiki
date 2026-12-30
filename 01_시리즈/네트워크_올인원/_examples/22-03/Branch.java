import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/**
 * 지점 하나. 두 지점이 마지막 자전거 한 대를 함께 팔아요.
 *   java Branch.java 서울 pay cp [왕복ms]   빌려주기 전에 상대 지점에 물어요. 못 물으면 거절해요
 *   java Branch.java 서울 pay ap [왕복ms]   일단 빌려주고, 상대에게는 나중에 알려요
 */
public class Branch {
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofMillis(500)).build();
    static final Set<String> holders = new TreeSet<>(); static final BlockingQueue<String> news = new LinkedBlockingQueue<>();
    static String peer; static long rtt;

    public static void main(String[] a) throws Exception {
        peer = "http://" + a[1] + ":8080"; boolean cp = a[2].equals("cp"); rtt = a.length > 3 ? Long.parseLong(a[3]) : 0; System.setProperty("sun.net.httpserver.nodelay", "true");
        var web = HttpServer.create(new InetSocketAddress(8080), 100); web.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        web.createContext("/rent/", x -> { String who = x.getRequestURI().getPath().substring(6); String no = cp ? askFirst(who) : tellLater(who); say(x, no == null ? 200 : no.startsWith("상대") ? 503 : 409, no == null ? who + "에게 빌려줌" : no); });
        web.createContext("/tell/", x -> { String who = x.getRequestURI().getPath().substring(6); synchronized (holders) { boolean free = holders.isEmpty() || holders.contains(who); if (free || !cp) holders.add(who); say(x, free ? 200 : 409, "ok"); } });
        web.createContext("/who", x -> { synchronized (holders) { say(x, 200, a[0] + " 장부: " + holders); if (x.getRequestMethod().equals("DELETE")) holders.clear(); } });
        web.start(); Thread.ofVirtual().start(Branch::spread); System.out.println(a[0] + " 지점 8080");
    }
    /** 먼저 묻기: 상대도 적어야 빌려줘요 */
    static String askFirst(String who) {
        synchronized (holders) { if (!holders.isEmpty()) return "이미 나갔어요"; holders.add(who); }
        try { if (tell(who) == 200) return null; synchronized (holders) { holders.remove(who); } return "이미 나갔어요"; }
        catch (Exception e) { synchronized (holders) { holders.remove(who); } return "상대 지점과 확인을 못 해서 못 빌려줘요"; }
    }
    /** 나중에 알리기: 내 장부만 보고 빌려줘요 */
    static String tellLater(String who) { synchronized (holders) { if (!holders.isEmpty()) return "이미 나갔어요"; holders.add(who); } news.add(who); return null; }
    static void spread() { while (true) try { String who = news.take(); while (true) try { tell(who); break; } catch (java.io.IOException e) { Thread.sleep(300); } } catch (InterruptedException e) { return; } }
    static int tell(String who) throws java.io.IOException, InterruptedException {
        Thread.sleep(rtt);                                                                           // 지점 사이의 거리를 흉내 내요
        return http.send(HttpRequest.newBuilder(URI.create(peer + "/tell/" + who)).timeout(Duration.ofSeconds(1)).build(), HttpResponse.BodyHandlers.ofString()).statusCode(); }
    static void say(HttpExchange x, int code, String body) throws java.io.IOException { byte[] b = body.getBytes("UTF-8"); x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b); x.close(); }
}

import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * 결제 서비스. 결제 하나에 0.3초가 걸려요.  java Pay.java [forget]
 *   POST   /pay/31?ms=300          31번 주문을 결제해요. die=before(적기 전) 또는 die=after(적은 뒤)면 그때 죽어요
 *   GET    /pay/31                 done(됐음), doing(하는 중), 404(모르는 주문). forget으로 켜면 하는 중인 것을 404로 답해요
 *   DELETE /pay/31                 "이 주문은 받지 마세요". 이미 됐으면 409예요
 *   GET    /sum                    지금까지의 결제
 */
public class Pay {
    static final Map<String, Integer> paid = new TreeMap<>(); static final Set<String> doing = new HashSet<>(), cancelled = new HashSet<>();

    public static void main(String[] a) throws Exception {
        boolean forget = a.length > 0; System.setProperty("sun.net.httpserver.nodelay", "true");
        var web = HttpServer.create(new InetSocketAddress(8080), 1024); web.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        web.createContext("/sum", x -> { synchronized (paid) { int n = paid.values().stream().mapToInt(i -> i).sum(); say(x, 200, "결제 " + n + "건, 두 번 넘게 된 주문 " + paid.values().stream().filter(i -> i > 1).count() + "개"); if (x.getRequestMethod().equals("DELETE")) { paid.clear(); doing.clear(); cancelled.clear(); } } });
        web.createContext("/pay/", x -> {
            String order = x.getRequestURI().getPath().substring(5), q = x.getRequestURI().getQuery() + "";
            switch (x.getRequestMethod()) {
                case "GET" -> { synchronized (paid) { if (paid.containsKey(order)) say(x, 200, "done"); else if (doing.contains(order) && !forget) say(x, 200, "doing"); else say(x, 404, "모르는 주문"); } }
                case "DELETE" -> { synchronized (paid) { if (paid.containsKey(order)) say(x, 409, "이미 결제됨"); else { cancelled.add(order); say(x, 200, "앞으로도 안 받음"); } } }
                default -> pay(x, order, q);
            }
        });
        web.start(); System.out.println("결제 8080");
    }
    static void pay(HttpExchange x, String order, String q) throws java.io.IOException {
        synchronized (paid) { doing.add(order); }
        var ms = Pattern.compile("ms=(\\d+)").matcher(q); rest(ms.find() ? Long.parseLong(ms.group(1)) : 300);
        if (q.contains("die=before")) Runtime.getRuntime().halt(1);
        synchronized (paid) { doing.remove(order); if (cancelled.contains(order)) { say(x, 409, "취소된 주문"); return; } paid.merge(order, 1, Integer::sum); }
        System.out.println(order + " 결제됨");
        if (q.contains("die=after")) rest(50);                                                     // 장부는 남기고 답만 못 하게, 아래에서 연결을 끊어요
        if (q.contains("die=after")) { x.close(); return; }
        say(x, 200, "ok");
    }
    static void rest(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }
    static void say(HttpExchange x, int code, String body) throws java.io.IOException { byte[] b = body.getBytes("UTF-8"); x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b); x.close(); }
}

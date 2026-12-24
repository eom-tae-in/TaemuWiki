import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 연습용 카드사. 실행: java FakeCard.java
 * 상태 바꾸기: curl -X POST 'localhost:8099/mode?ok'   (ok, slow: 받아 놓고 5초 뒤에 답함, down: 503)
 * 장부 보기:   curl localhost:8099/report
 */
public class FakeCard {
    record Deal(int amount, String state) { }                                     // APPROVED, CANCELED

    static final Map<String, Deal> ledger = new ConcurrentHashMap<>();
    static final AtomicInteger calls = new AtomicInteger();
    static volatile String mode = "ok";

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8099), 1000);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/approvals", FakeCard::approve);
        server.createContext("/cancels", FakeCard::cancel);
        server.createContext("/mode", e -> { mode = e.getRequestURI().getQuery(); reply(e, 200, "\"" + mode + "\""); });
        server.createContext("/report", FakeCard::report);
        server.start();
        System.out.println("카드사가 8099에서 기다려요");
    }

    static void approve(HttpExchange e) throws IOException {
        calls.incrementAndGet();
        String body = new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (mode.equals("down")) { reply(e, 503, "{}"); return; }
        if (field(body, "billingKey").startsWith("poor")) { reply(e, 422, "{\"approved\":false,\"reason\":\"한도 초과\"}"); return; }
        int amount = Integer.parseInt(field(body, "amount"));
        Deal deal = ledger.computeIfAbsent(field(body, "orderNo"), no -> new Deal(amount, "APPROVED"));       // 같은 번호는 한 번만
        rest(mode.equals("slow") ? 5_000 : 80);                                   // 장부에는 이미 적었는데 답이 늦어요
        if (deal.state().equals("CANCELED")) { reply(e, 422, "{\"approved\":false,\"reason\":\"취소된 주문\"}"); return; }
        reply(e, 200, "{\"approved\":true,\"reason\":null}");
    }

    static void cancel(HttpExchange e) throws IOException {
        calls.incrementAndGet();
        String body = new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (mode.equals("down")) { reply(e, 503, "{}"); return; }
        ledger.compute(field(body, "orderNo"), (no, deal) -> new Deal(deal == null ? 0 : deal.amount(), "CANCELED"));   // 본 적 없어도 적어 둬요
        rest(80);
        reply(e, 200, "{}");
    }

    static void report(HttpExchange e) throws IOException {
        long approved = ledger.values().stream().filter(d -> d.state().equals("APPROVED")).count();
        long money = ledger.values().stream().filter(d -> d.state().equals("APPROVED")).mapToLong(Deal::amount).sum();
        reply(e, 200, "{\"calls\":%d,\"approved\":%d,\"canceled\":%d,\"money\":%d}".formatted(calls.get(), approved, ledger.size() - approved, money));
    }

    static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"?([^\",}]+)").matcher(json);
        return m.find() ? m.group(1) : "";
    }

    static void rest(int millis) {
        try { Thread.sleep(millis); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
    }

    static void reply(HttpExchange e, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().set("Content-Type", "application/json");
        e.sendResponseHeaders(status, bytes.length);
        e.getResponseBody().write(bytes);
        e.close();
    }
}

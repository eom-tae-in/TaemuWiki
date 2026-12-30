import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.Executors;

/**
 * 자전거 대여. 같은 일을 한 프로그램 안에서도, 네 프로그램으로 나눠서도 해요.
 *   java Rental.java one      8080에서 혼자 모두 해요 (모놀리식)
 *   java Rental.java rental   8080에서 받아 bike, pay, point에 HTTP로 부탁해요 (MSA)
 *   java Rental.java bike     부탁받은 일만 해요. pay와 point도 같아요
 *   끝에 broken을 붙이면 마일리지 일이 실패해요
 */
public class Rental {
    static final List<String> book = new ArrayList<>();                                        // 이 프로그램의 장부
    static boolean broken;
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    public static void main(String[] a) throws Exception {
        System.setProperty("sun.net.httpserver.nodelay", "true"); broken = a.length > 1;
        var web = HttpServer.create(new InetSocketAddress(8080), 1024); web.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        web.createContext("/rent", x -> say(x, a[0].equals("one") ? together() : apart()));
        web.createContext("/do", x -> say(x, work(a[0])));
        web.createContext("/book", x -> { synchronized (book) { say(x, a[0] + " 장부 " + book.size() + "줄"); if (x.getRequestMethod().equals("DELETE")) book.clear(); } });
        web.start(); System.out.println(a[0] + " 8080");
    }

    /** 한 프로그램: 함수 세 번. 하나라도 실패하면 장부를 되돌려요 */
    static String together() {
        synchronized (book) { int before = book.size();
            try { work("bike"); work("pay"); work("point"); return "대여 완료"; }
            catch (RuntimeException e) { while (book.size() > before) book.removeLast(); return "실패: " + e.getMessage(); } }
    }
    /** 네 프로그램: HTTP 세 번. 앞의 둘은 이미 남의 장부에 적혔어요 */
    static String apart() {
        for (String name : List.of("bike", "pay", "point")) {
            try { var r = http.send(HttpRequest.newBuilder(URI.create("http://" + name + ":8080/do")).build(), HttpResponse.BodyHandlers.ofString()); if (r.statusCode() != 200) return "실패: " + name; }
            catch (Exception e) { return "실패: " + name + "에 못 닿음"; }
        }
        work("rental"); return "대여 완료";
    }
    static String work(String what) { if (what.equals("point") && broken) throw new IllegalStateException("point"); synchronized (book) { book.add(what); } return "ok"; }
    static void say(HttpExchange x, String body) throws java.io.IOException {
        byte[] b = body.getBytes("UTF-8"); x.sendResponseHeaders(body.startsWith("실패") ? 500 : 200, b.length); x.getResponseBody().write(b); x.close(); }
}

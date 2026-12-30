import java.net.URI; import java.net.http.*; import java.time.Duration;

/** 주소를 차례로 불러 보고, 결과나 예외의 까닭을 보여 줘요 */
public class Tls {
    public static void main(String[] a) {
        for (String url : a) try {
            var r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.ofString());
            var s = r.sslSession().map(x -> x.getProtocol() + " " + x.getCipherSuite()).orElse("암호화 없음");
            System.out.println(url + "\n   " + r.statusCode() + "  " + s);
        } catch (Exception e) {
            System.out.println(url); String before = "";
            for (Throwable t = e; t != null; t = t.getCause()) { String m = "" + t.getMessage(); if (!m.equals(before)) System.out.println("   " + t.getClass().getSimpleName() + ": " + m); before = m; }
        }
    }
}

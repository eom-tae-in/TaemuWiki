import java.net.URI; import java.net.http.*; import java.time.*; import java.time.format.DateTimeFormatter; import javax.net.ssl.SSLContext;

/** 세 손님이 3초마다 같은 곳을 불러요. 연결을 이어 쓰는 손님, 연결만 새로 맺는 손님, 앱을 새로 켠 것처럼 아무 기억도 없는 손님. 주소 초 */
public class Night {
    static HttpRequest q;
    static String call(HttpClient c) {
        try { return "" + c.send(q, HttpResponse.BodyHandlers.ofString()).statusCode(); }
        catch (Exception e) { Throwable t = e; while (t.getCause() != null) t = t.getCause(); return t.getClass().getSimpleName(); } }
    static HttpClient fresh() throws Exception { var s = SSLContext.getInstance("TLS"); s.init(null, null, null); return HttpClient.newBuilder().sslContext(s).build(); }
    public static void main(String[] a) throws Exception {
        q = HttpRequest.newBuilder(URI.create(a[0])).timeout(Duration.ofSeconds(5)).build(); var keep = HttpClient.newHttpClient(); long end = System.currentTimeMillis() + 1000L * Integer.parseInt(a[1]);
        System.out.println("시각      이어 씀  새 연결  새로 켠 앱");
        while (System.currentTimeMillis() < end) {
            System.out.printf("%s  %-7s  %-7s  %s%n", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")), call(keep), call(HttpClient.newHttpClient()), call(fresh())); Thread.sleep(3000); }
    }
}

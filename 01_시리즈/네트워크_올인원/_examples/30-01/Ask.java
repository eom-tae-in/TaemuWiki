import java.io.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

/** 부르는 앱. java Ask http://pay.example.com:8080/pay [n=1 every=0 connect=2000 read=2000 via=socket|http method=GET|POST(via=http일 때)]
    via=socket은 java.net.Socket(JDBC 드라이버와 같은 길), via=http는 java.net.http.HttpClient예요 */
class Ask {
    static final Map<String, String> O = new HashMap<>(Map.of("n", "1", "every", "0", "connect", "2000", "read", "2000", "via", "socket", "method", "GET"));
    static int num(String k) { return Integer.parseInt(O.get(k)); }
    static double ms(long from) { return (System.nanoTime() - from) / 1e6; }

    static String bySocket(URI u) throws IOException {
        long t = System.nanoTime(); var ip = InetAddress.getByName(u.getHost()); double name = ms(t);
        t = System.nanoTime();
        try (var s = new Socket()) {
            s.connect(new InetSocketAddress(ip, u.getPort() < 0 ? 80 : u.getPort()), num("connect")); double con = ms(t);
            t = System.nanoTime(); s.setSoTimeout(num("read"));
            s.getOutputStream().write(("GET " + u.getRawPath() + (u.getRawQuery() == null ? "" : "?" + u.getRawQuery()) + " HTTP/1.1\r\nHost: " + u.getHost() + "\r\nConnection: close\r\n\r\n").getBytes());
            String line = new BufferedReader(new InputStreamReader(s.getInputStream())).readLine();
            if (line == null) throw new EOFException("답을 받기 전에 상대가 닫았어요");
            return "%s  이름 %.0fms, 연결 %.0fms, 답 %.0fms (%s)".formatted(line, name, con, ms(t), ip.getHostAddress());
        }
    }

    static HttpClient client;
    static String byHttp(URI u) throws Exception {
        if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(num("connect"))).version(HttpClient.Version.HTTP_1_1).build();
        long t = System.nanoTime();
        var r = client.send(HttpRequest.newBuilder(u).method(O.get("method"), HttpRequest.BodyPublishers.noBody()).timeout(Duration.ofMillis(num("read"))).build(), HttpResponse.BodyHandlers.ofString());
        return "HTTP " + r.statusCode() + "  모두 %.0fms".formatted(ms(t));
    }

    public static void main(String[] a) throws Exception {
        for (int i = 1; i < a.length; i++) { var kv = a[i].split("=", 2); O.put(kv[0], kv[1]); }
        long start = System.nanoTime();
        for (int i = 0; i < num("n"); i++) {
            if (i > 0) Thread.sleep(num("every"));
            long t = System.nanoTime(); String at = num("n") > 1 ? "%5.1f초  ".formatted(ms(start) / 1000) : "";
            try { System.out.println(at + (O.get("via").equals("http") ? byHttp(URI.create(a[0])) : bySocket(URI.create(a[0])))); }
            catch (Exception e) {
                System.out.printf("%s실패 %.0fms  %s%n", at, ms(t), e);
                for (Throwable c = e.getCause(); c != null; c = c.getCause()) System.out.println("  Caused by: " + c);
            }
        }
    }
}

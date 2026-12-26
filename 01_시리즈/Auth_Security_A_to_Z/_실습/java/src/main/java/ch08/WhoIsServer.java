package ch08;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.SSLContext;
import kit.Tls;

/** 같은 주소로 불렀을 때, 누구의 서버까지 믿고 토큰을 보내나요? */
public class WhoIsServer {
    static final String NAME = "rental.example.test";
    record Server(String what, HttpsServer http, AtomicReference<String> got) { String url() { return "https://" + NAME + ":" + http.getAddress().getPort() + "/rentals/R1"; } }

    static Server open(String what, Tls.Ca ca, Path cert) throws Exception {
        var got = new AtomicReference<String>();
        var http = HttpsServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        http.setHttpsConfigurator(new HttpsConfigurator(ca.server(cert)));
        http.createContext("/", e -> { got.set(e.getRequestHeaders().getFirst("Authorization")); e.sendResponseHeaders(200, -1); e.close(); });
        http.start(); return new Server(what, http, got);
    }

    public static void main(String[] args) throws Exception {
        Tls.hosts(NAME, "blog.example.test");
        var ours = Tls.ca("AS Lab CA"); var other = Tls.ca("Somebody Else CA");
        var servers = new Server[]{
                open("진짜 서버", ours, ours.issue(NAME, 1)), open("다른 이름의 인증서", ours, ours.issue("blog.example.test", 1)),
                open("기한이 지난 인증서", ours, ours.issue(NAME, -3)), open("아무나 만든 인증서", other, other.issue(NAME, 1))};
        int[] w = {22, 24, 24, 16};
        row(w, "만난 서버", "로컬 CA를 믿음", "공인 기관만 믿음", "확인을 끔");
        for (var s : servers) row(w, s.what, ask(s, ours.client(), false), ask(s, Tls.context(null), false), ask(s, Tls.blind(), true));
        for (var s : servers) s.http.stop(0);
        System.exit(0);
    }
    static String ask(Server s, SSLContext how, boolean anyName) {
        s.got.set(null);
        try { Tls.call(how, anyName, s.url(), "TOKEN-CANARY"); } catch (Exception e) { return why(e); }
        return s.got.get().contains("TOKEN-CANARY") ? "토큰을 보냄" : "?";
    }
    static String why(Throwable e) {
        String all = ""; for (Throwable t = e; t != null; t = t.getCause()) all += t + "\n";
        if (all.contains("No name matching") || all.contains("No subject alternative")) return "멈춤: 이름 다름";
        if (all.contains("NotAfter") || all.contains("expired") || all.contains("validity check failed")) return "멈춤: 기한 지남";
        if (all.contains("unable to find valid certification path") || all.contains("PKIX path building")) return "멈춤: 모르는 발급자";
        return e.toString();
    }
}

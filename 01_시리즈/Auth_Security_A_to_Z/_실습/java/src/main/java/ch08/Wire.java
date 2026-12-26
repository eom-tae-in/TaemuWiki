package ch08;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import kit.Tls;

/** 길 가운데서 지나가는 바이트를 모두 적어 두면 무엇이 보일까요? */
public class Wire {
    static final String NAME = "rental.example.test";
    static { Tls.hosts(NAME); }                       // 주소를 처음 쓰기 전에 정해야 해요
    static final InetAddress HERE = InetAddress.getLoopbackAddress();

    /** 두 곳 사이에 끼어 앉아 지나가는 것을 적어요. 고치지는 않아요. */
    static final class Tap implements AutoCloseable {
        final ServerSocket door = new ServerSocket(0, 50, HERE); final ByteArrayOutputStream seen = new ByteArrayOutputStream();
        Tap(int to) throws Exception {
            Thread.ofVirtual().start(() -> {
                while (true) try {
                    Socket a = door.accept(), b = new Socket(HERE, to); pump(a.getInputStream(), b.getOutputStream()); pump(b.getInputStream(), a.getOutputStream());
                } catch (Exception e) { return; }
            });
        }
        void pump(InputStream in, OutputStream out) {
            Thread.ofVirtual().start(() -> { try { byte[] b = new byte[8192]; for (int n; (n = in.read(b)) > 0; ) { synchronized (seen) { seen.write(b, 0, n); } out.write(b, 0, n); out.flush(); } } catch (Exception e) { } });
        }
        String has(String mark) { synchronized (seen) { return seen.toString(ISO_8859_1).contains(mark) ? "보임" : "-"; } }
        int port() { return door.getLocalPort(); }
        @Override public void close() throws Exception { door.close(); }
    }

    public static void main(String[] args) throws Exception {
        var ca = Tls.ca("AS Lab CA");
        // 대여 API: 평문으로만 들어요
        var api = HttpServer.create(new InetSocketAddress(HERE, 0), 0);
        api.createContext("/", e -> { byte[] b = "{\"bikeId\":\"BIKE-CANARY\"}".getBytes(); e.sendResponseHeaders(200, b.length); e.getResponseBody().write(b); e.close(); }); api.start();
        var inside = new Tap(api.getAddress().getPort());
        // 앞단: TLS를 풀고 대여 API에 평문으로 넘겨요
        var front = HttpsServer.create(new InetSocketAddress(HERE, 0), 0); front.setHttpsConfigurator(new HttpsConfigurator(ca.server(ca.issue(NAME, 1))));
        front.createContext("/", e -> { byte[] b = get("http://127.0.0.1:" + inside.port() + e.getRequestURI(), e.getRequestHeaders().getFirst("Authorization")); e.sendResponseHeaders(200, b.length); e.getResponseBody().write(b); e.close(); }); front.start();
        var plain = new Tap(api.getAddress().getPort()); var secure = new Tap(front.getAddress().getPort());

        get("http://" + NAME + ":" + plain.port() + "/rentals/RIDE-CANARY", "Bearer TOKEN-CANARY");
        Tls.call(ca.client(), false, "https://" + NAME + ":" + secure.port() + "/rentals/RIDE-CANARY", "TOKEN-CANARY"); nap(200);

        int[] w = {26, 14, 20, 22};
        row(w, "길 가운데서 찾은 것", "HTTP", "HTTPS(앞단까지)", "앞단에서 API까지");
        for (String[] m : new String[][]{{"서버 이름", NAME}, {"주소의 대여 번호", "RIDE-CANARY"}, {"토큰", "TOKEN-CANARY"}, {"답의 자전거 번호", "BIKE-CANARY"}})
            row(w, m[0], plain.has(m[1]), secure.has(m[1]), m[0].equals("서버 이름") ? "해당 없음" : inside.has(m[1]));
        row(w, "지나간 바이트 수", plain.seen.size() > 0 ? "보임" : "-", secure.seen.size() > 0 ? "보임" : "-", "보임");
        System.exit(0);
    }
    static byte[] get(String url, String auth) throws java.io.IOException {
        var c = (HttpURLConnection) URI.create(url).toURL().openConnection(java.net.Proxy.NO_PROXY); if (auth != null) c.setRequestProperty("Authorization", auth); return c.getInputStream().readAllBytes();
    }
}

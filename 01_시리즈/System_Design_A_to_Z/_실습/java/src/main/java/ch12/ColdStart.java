package ch12;

import static lab.Lab.*;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;

/** 먼 서버와 처음 이야기할 때 왕복을 몇 번 하는지, 한 걸음씩 재요. 거리는 바이트를 늦게 넘기는 중계기로 흉내 내요. */
public class ColdStart {
    static final char[] PASS = "lab-only".toCharArray();

    /** 받은 바이트를 왕복 시간의 절반 뒤에 넘겨요. 연결도 왕복 한 번 뒤에 "이어졌어요"를 알려요. */
    static int farAway(int target, int rtt) throws IOException {
        var door = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.startVirtualThread(() -> {
            while (true) try {
                var in = door.accept(); in.setTcpNoDelay(true);
                Thread.startVirtualThread(() -> { try {
                    Thread.sleep(rtt); in.getOutputStream().write('!');       // SYN이 가고 SYN+ACK가 오는 시간
                    var out = new Socket("127.0.0.1", target); out.setTcpNoDelay(true);
                    late(in, out, rtt / 2.0); late(out, in, rtt / 2.0);
                } catch (Exception e) { throw new IllegalStateException(e); } });
            } catch (IOException e) { return; }
        });
        return door.getLocalPort();
    }
    record Piece(long due, byte[] data) {}
    static void late(Socket from, Socket to, double ms) {
        var road = new LinkedBlockingQueue<Piece>();
        Thread.startVirtualThread(() -> { try {
            var buffer = new byte[16384]; int n;
            while ((n = from.getInputStream().read(buffer)) > 0) road.add(new Piece(System.nanoTime() + (long) (ms * 1e6), Arrays.copyOf(buffer, n)));
            road.add(new Piece(0, null));
        } catch (IOException e) { road.add(new Piece(0, null)); } });
        Thread.startVirtualThread(() -> { try {
            while (true) {
                var p = road.take(); if (p.data == null) { to.close(); return; }
                long wait = p.due - System.nanoTime(); if (wait > 0) TimeUnit.NANOSECONDS.sleep(wait);
                to.getOutputStream().write(p.data);
            }
        } catch (Exception e) { /* 상대가 끊었어요 */ } });
    }

    static HttpsServer server(SSLContext tls) throws Exception {
        var s = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setHttpsConfigurator(new HttpsConfigurator(tls));
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> { try { Thread.sleep(20); } catch (InterruptedException e) { return; }     // 우리 앱이 일하는 시간
            x.getRequestBody().readAllBytes(); x.sendResponseHeaders(200, 2); x.getResponseBody().write("ok".getBytes()); x.close(); });
        s.start(); return s;
    }
    static KeyStore store() throws Exception {                      // 실습에서만 쓰고 버리는 인증서
        var f = Files.createTempDirectory("tls").resolve("lab.p12");
        var made = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(), "-genkeypair", "-alias", "lab", "-keyalg", "EC", "-dname", "CN=localhost",
            "-ext", "san=dns:localhost", "-storetype", "PKCS12", "-keystore", f.toString(), "-storepass", new String(PASS)).redirectErrorStream(true).start();
        made.getInputStream().readAllBytes(); if (made.waitFor() != 0) throw new IllegalStateException("인증서를 못 만들었어요");
        var store = KeyStore.getInstance("PKCS12"); try (var in = Files.newInputStream(f)) { store.load(in, PASS); }
        return store;
    }
    /** 부를 때마다 기억이 없는 새 손님이에요. 같은 것을 쓰면 지난 열쇠를 이어 써서 왕복이 줄어요. */
    static SSLContext tls(KeyStore store) throws Exception {
        var keys = KeyManagerFactory.getInstance("PKIX"); keys.init(store, PASS);
        var trust = TrustManagerFactory.getInstance("PKIX"); trust.init(store);
        var c = SSLContext.getInstance("TLS"); c.init(keys.getKeyManagers(), trust.getTrustManagers(), null); return c;
    }

    // #region steps
    /** 처음 여는 연결. 걸음마다 상대가 답할 때까지 기다려요. */
    static double[] cold(SSLContext tls, int port, int rtt, String version) throws Exception {
        long t0 = System.nanoTime();
        Thread.sleep(rtt);                                       // 이름 묻기: 왕복 1번으로 흉내
        long t1 = System.nanoTime();
        var road = new Socket("127.0.0.1", port); road.setTcpNoDelay(true);
        road.getInputStream().read();                            // TCP 연결: "이어졌어요"를 들어요
        long t2 = System.nanoTime();
        var safe = (SSLSocket) tls.getSocketFactory().createSocket(road, "localhost", port, true);
        safe.setEnabledProtocols(new String[]{version});
        safe.startHandshake();                                   // 인증서 확인과 열쇠 정하기
        long t3 = System.nanoTime();
        ask(safe);                                               // 진짜 요청
        long t4 = System.nanoTime();
        ask(safe);                                               // 같은 연결로 한 번 더
        long t5 = System.nanoTime();
        safe.close();
        return new double[]{t1 - t0, t2 - t1, t3 - t2, t4 - t3, t4 - t0, t5 - t4};
    }
    // #endregion
    static void ask(Socket s) throws IOException {
        s.getOutputStream().write("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".getBytes());
        var in = s.getInputStream(); var seen = new StringBuilder();
        while (seen.indexOf("\r\n\r\nok") < 0) { int b = in.read(); if (b < 0) throw new EOFException(); seen.append((char) b); }
    }

    public static void main(String[] a) throws Exception {
        System.setProperty("sun.net.httpserver.nodelay", "true");     // 작은 조각을 모으지 않고 바로 보내기
        var keys = store(); var origin = server(tls(keys)); var tls = tls(keys);
        cold(tls, farAway(origin.getAddress().getPort(), 0), 0, "TLSv1.3"); cold(tls, farAway(origin.getAddress().getPort(), 0), 0, "TLSv1.2");   // 준비 운동
        say("왕복   TLS    이름   TCP   TLS   요청   처음 합계   이어 쓰면");
        for (int rtt : new int[]{10, 160}) for (var v : new String[]{"TLSv1.2", "TLSv1.3"}) {
            int road = farAway(origin.getAddress().getPort(), rtt);
            var runs = new ArrayList<double[]>(); for (int i = 0; i < 7; i++) runs.add(cold(tls(keys), road, rtt, v));
            var mid = new double[6]; for (int k = 0; k < 6; k++) { int at = k; mid[k] = runs.stream().mapToDouble(r -> r[at] / 1e6).sorted().toArray()[3]; }
            say("%3dms  %s  %4.0f  %4.0f  %4.0f  %4.0f   %5.0fms    %4.0fms", rtt, v.substring(4), mid[0], mid[1], mid[2], mid[3], mid[4], mid[5]);
        }
        System.exit(0);
    }
}

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;

/**
 * 24-07 ⑩ 진짜 TLS 1.3에서 X25519MLKEM768이 골라지는지 — 서버와 클라이언트를 서로 다른 JDK로 띄우고, 가운데서 바이트를 엿봐요.
 * 실행: java TlsHybrid.java <이름=JDK 폴더> ...   예) java TlsHybrid.java 26=/opt/jdk-26 27=/opt/jdk-27  (지금 JDK는 자동으로 들어가요)
 */
public class TlsHybrid {
    static final Path W = Path.of("work-tls");
    static final char[] PW = "changeit".toCharArray();

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("server")) { server(Path.of(a[1])); return; }
        if (a.length > 0 && a[0].equals("client")) { client(Path.of(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])); return; }
        Map<String, String> jdk = new LinkedHashMap<>();
        jdk.put(Runtime.version().toString().replaceAll("[+-].*", ""), System.getProperty("java.home"));
        for (String s : a) jdk.put(s.substring(0, s.indexOf('=')), s.substring(s.indexOf('=') + 1));
        clean();
        Files.createDirectories(W);
        try {
            String home = System.getProperty("java.home");
            exec(List.of(home + "/bin/javac", "--release", "25", "-d", W.toString(), "TlsHybrid.java"));
            exec(List.of(home + "/bin/keytool", "-genkeypair", "-alias", "s", "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=localhost", "-ext", "san=dns:localhost",
                    "-validity", "2", "-keystore", W.resolve("s.p12").toString(), "-storepass", new String(PW)));
            System.out.println("⑩ 서버 × 클라이언트 — 협상된 키 교환 그룹과 첫 메시지 크기");
            for (String s : jdk.keySet()) for (String c : jdk.keySet()) pair(s, jdk.get(s), c, jdk.get(c));
            String last = jdk.keySet().stream().reduce((x, y) -> y).orElseThrow();
            System.out.println("\n⑪ 핸드셰이크 한 번의 시간 (JDK " + last + "끼리, 데운 뒤 200번의 가운데값, 세션 재개 없이)");
            for (String g : new String[] {"X25519MLKEM768", "x25519", "SecP256r1MLKEM768", "SecP384r1MLKEM1024"}) {
                System.out.println("  " + g + " → " + run(jdk.get(last), jdk.get(last), 400, "-Djdk.tls.namedGroups=" + g));
            }
        } finally {
            clean();
        }
    }

    static void pair(String sn, String s, String cn, String c) throws Exception {
        System.out.println("  서버 " + sn + " · 클라이언트 " + cn + " → " + run(s, c, 1));
    }

    static String run(String sHome, String cHome, int n, String... opts) throws Exception {
        Process srv = start(sHome, opts, "server", W.resolve("s.p12").toString());
        try {
            int port = Integer.parseInt(srv.inputReader().readLine().strip());
            try (ServerSocket tap = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
                Tap t = new Tap(tap, port);
                if (n == 1) Thread.ofVirtual().start(t);
                Process cli = start(cHome, opts, "client", W.resolve("s.p12").toString(), String.valueOf(n == 1 ? tap.getLocalPort() : port), String.valueOf(n));
                String out = new String(cli.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
                cli.waitFor();
                return n == 1 ? t.describe() + " | " + out : out;
            }
        } finally {
            srv.destroy();
        }
    }

    static Process start(String home, String[] opts, String... args) throws IOException {
        List<String> cmd = new ArrayList<>(List.of(home + "/bin/java", "-Dstdout.encoding=UTF-8"));
        cmd.addAll(List.of(opts));
        cmd.addAll(List.of("-cp", W.toString(), "TlsHybrid"));
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        pb.environment().remove("_JAVA_OPTIONS");
        return pb.start();
    }

    // ---------- 서버와 클라이언트 ----------

    static SSLContext context(Path p12) throws Exception {
        KeyStore ks = KeyStore.getInstance(p12.toFile(), PW);
        KeyManagerFactory k = KeyManagerFactory.getInstance("PKIX");
        k.init(ks, PW);
        KeyStore trust = KeyStore.getInstance("PKCS12");
        trust.load(null, null);
        trust.setCertificateEntry("s", ks.getCertificate("s"));
        TrustManagerFactory t = TrustManagerFactory.getInstance("PKIX");
        t.init(trust);
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(k.getKeyManagers(), t.getTrustManagers(), null);
        return c;
    }

    static void server(Path p12) throws Exception {
        SSLServerSocket ss = (SSLServerSocket) context(p12).getServerSocketFactory().createServerSocket(0, 50, InetAddress.getLoopbackAddress());
        System.out.println(ss.getLocalPort());
        while (true) {
            Socket s = ss.accept();
            s.setTcpNoDelay(true);   // 없으면 네이글 + 지연 ACK로 왕복마다 40ms가 끼어들어요 (22-02)
            Thread.ofVirtual().start(() -> {
                try (s) { s.getInputStream().read(); s.getOutputStream().write('k'); } catch (IOException e) { }
            });
        }
    }

    static void client(Path p12, int port, int n) throws Exception {
        long[] t = new long[n];
        String proto = "";
        for (int i = 0; i < n; i++) {
            SSLContext ctx = n == 1 || i == 0 ? (shared = context(p12)) : shared;
            try (SSLSocket s = (SSLSocket) ctx.getSocketFactory().createSocket(InetAddress.getLoopbackAddress(), port)) {
                s.setTcpNoDelay(true);
                long b = System.nanoTime();
                s.startHandshake();
                t[i] = System.nanoTime() - b;
                proto = s.getSession().getProtocol();
                s.getOutputStream().write('h');
                s.getInputStream().read();
                s.getSession().invalidate();
            }
        }
        if (n == 1) { System.out.println(proto); return; }
        long[] warm = Arrays.copyOfRange(t, n / 2, n);
        Arrays.sort(warm);
        System.out.printf("%.2f ms (%s)%n", warm[warm.length / 2] / 1e6, proto);
    }

    static SSLContext shared;

    // ---------- 가운데서 엿보기 ----------

    static class Tap implements Runnable {
        final ServerSocket in;
        final int target;
        volatile byte[] hello = new byte[0], reply = new byte[0];
        volatile Thread up;

        Tap(ServerSocket in, int target) { this.in = in; this.target = target; }

        public void run() {
            try (Socket c = in.accept(); Socket s = new Socket(InetAddress.getLoopbackAddress(), target)) {
                Thread down = Thread.ofVirtual().start(() -> { reply = pump(s, c); });
                hello = pump(c, s);
                down.join();
            } catch (Exception e) { }
        }

        /** 그대로 넘기면서 첫 레코드(ClientHello 또는 ServerHello)를 남겨요. */
        static byte[] pump(Socket from, Socket to) {
            byte[] first = new byte[0];
            try {
                DataInputStream i = new DataInputStream(from.getInputStream());
                OutputStream o = to.getOutputStream();
                byte[] head = i.readNBytes(5);
                byte[] body = i.readNBytes(((head[3] & 0xff) << 8) | (head[4] & 0xff));
                first = body;
                o.write(head);
                o.write(body);
                byte[] b = new byte[8192];
                for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n);
                to.shutdownOutput();
            } catch (IOException | IndexOutOfBoundsException e) { }
            return first;
        }

        String describe() throws InterruptedException {
            for (int i = 0; i < 50 && (hello.length == 0 || reply.length == 0); i++) Thread.sleep(50);
            return "키 교환 " + shares(reply, false) + " | ClientHello " + hello.length + "바이트(키 공유 " + shares(hello, true) + ") | ServerHello " + reply.length + "바이트";
        }

        /** 핸드셰이크 메시지에서 key_share(51번 확장)만 읽어요. */
        static List<String> shares(byte[] m, boolean client) {
            List<String> out = new ArrayList<>();
            ByteBuffer b = ByteBuffer.wrap(m);
            b.position(4 + 2 + 32);
            b.position(b.get() + b.position());
            if (client) { b.position((b.getShort() & 0xffff) + b.position()); b.position(b.get() + b.position()); }
            else b.position(b.position() + 3);
            int end = (b.getShort() & 0xffff) + b.position();
            while (b.position() < end) {
                int type = b.getShort() & 0xffff, len = b.getShort() & 0xffff, next = b.position() + len;
                if (type == 51) {
                    if (client) b.getShort();
                    while (b.position() < next) {
                        int g = b.getShort() & 0xffff, l = b.getShort() & 0xffff;
                        out.add(name(g) + " " + l + "B");
                        b.position(b.position() + l);
                    }
                }
                b.position(next);
            }
            return out;
        }

        static String name(int g) {
            return switch (g) { case 0x11ec -> "X25519MLKEM768"; case 0x001d -> "x25519"; case 0x0017 -> "secp256r1"; default -> "0x" + Integer.toHexString(g); };
        }
    }

    static void exec(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new IllegalStateException(out);
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (var s = Files.walk(W)) {
            for (Path p : s.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

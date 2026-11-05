import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * 22-02 TCP 소켓 프로그래밍 — 실습 (같은 폴더의 MiniDump.java를 함께 써요. JDK 22+ 여러 파일 소스 실행)
 *   ① 한 연결의 일생: 패킷(상대 순서 번호)과 /proc/net/tcp의 상태    ② 백로그: accept 전에 연결이 끝나 있음, 가득 차면 연결 시간 초과
 *   ③ 경계 없는 흐름: write 3번 → read 1번, 1MB → read 여러 번, 길이 접두로 경계 만들기   ④ 반쯤 닫기(shutdownOutput)와 -1
 *   ⑤ 오류 사전: refused / read timeout / reset / broken pipe / SO_LINGER 0   ⑥ Nagle + 지연 ACK   ⑦ 누가 TIME_WAIT를 갖나
 * 실행: 리눅스 root (①③⑤의 패킷 캡처)
 *   java --enable-native-access=ALL-UNNAMED -Dstdout.encoding=UTF-8 TcpLab.java
 */
public class TcpLab {
    static final InetAddress LO;
    static { try { LO = InetAddress.getByName("127.0.0.1"); } catch (UnknownHostException e) { throw new ExceptionInInitializerError(e); } }

    public static void main(String[] args) throws Exception {
        lifecycle();
        backlog();
        stream();
        halfClose();
        errors();
        nagle();
        timeWait();
    }

    // ① ------------------------------------------------------------------
    static void lifecycle() throws Exception {
        System.out.println("① 한 연결의 일생 — 패킷과 상태");
        try (ServerSocket ss = new ServerSocket(0, 50, LO)) {
            int port = ss.getLocalPort();
            MiniDump d = MiniDump.start(Set.of(port));
            System.out.println("  [리슨]        " + states(port));
            Socket c = new Socket(LO, port);
            Socket s = ss.accept();
            System.out.println("  [연결 후]     " + states(port));
            c.getOutputStream().write("hello".getBytes());
            byte[] b = s.getInputStream().readNBytes(5);
            s.getOutputStream().write(new String(b).toUpperCase().getBytes());
            c.getInputStream().readNBytes(5);
            c.close();
            Thread.sleep(50);
            System.out.println("  [클라 close]  " + states(port));
            System.out.println("  서버 read() = " + s.getInputStream().read() + "  ← 상대의 FIN = 흐름의 끝");
            s.close();
            Thread.sleep(50);
            System.out.println("  [서버 close]  " + states(port));
            printPackets(d.stop(), port);
        }
    }

    // ② ------------------------------------------------------------------
    static void backlog() throws Exception {
        System.out.println("\n② 백로그 — accept()를 부르지 않는 서버(backlog=2)");
        try (ServerSocket ss = new ServerSocket(0, 2, LO)) {
            List<Socket> ok = new ArrayList<>();
            for (int i = 1; i <= 5; i++) {
                Socket c = new Socket();
                long t0 = System.nanoTime();
                try {
                    c.connect(new InetSocketAddress(LO, ss.getLocalPort()), 700);
                    c.getOutputStream().write(("early" + i).getBytes());
                    ok.add(c);
                    System.out.printf("  클라 %d: 연결 성공 (%.1f ms) — 서버는 아직 accept 안 했는데 \"early%d\"까지 보냄%n", i, (System.nanoTime() - t0) / 1e6, i);
                } catch (SocketTimeoutException e) {
                    System.out.printf("  클라 %d: %s: %s (%.0f ms)%n", i, e.getClass().getSimpleName(), e.getMessage(), (System.nanoTime() - t0) / 1e6);
                    c.close();
                }
            }
            System.out.println("  이제 accept():");
            ss.setSoTimeout(200);
            for (int i = 0; i < ok.size(); i++) {
                try (Socket s = ss.accept()) {
                    s.setSoTimeout(200);
                    byte[] buf = new byte[16];
                    int n = s.getInputStream().read(buf);
                    System.out.println("    받은 연결 상대 포트 " + (s.getPort() == ok.get(i).getLocalPort() ? "= 클라 " + (i + 1) : "?") + ", 이미 와 있던 데이터 \"" + new String(buf, 0, n) + "\"");
                }
            }
            for (Socket c : ok) c.close();
        }
    }

    // ③ ------------------------------------------------------------------
    static void stream() throws Exception {
        System.out.println("\n③ 경계 없는 바이트 흐름");
        try (ServerSocket ss = new ServerSocket(0, 50, LO)) {
            int port = ss.getLocalPort();
            MiniDump d = MiniDump.start(Set.of(port));
            try (Socket c = new Socket(LO, port); Socket s = ss.accept()) {
                OutputStream out = c.getOutputStream();
                out.write('A');
                out.write('B');
                out.write('C');
                Thread.sleep(100);
                byte[] buf = new byte[100];
                int n = s.getInputStream().read(buf);
                System.out.println("  클라 write 3번(A, B, C) → 서버 read 1번 = " + n + "바이트 \"" + new String(buf, 0, n) + "\"");
            }
            List<MiniDump.Pkt> ps = d.stop();
            List<String> segs = new ArrayList<>();
            for (MiniDump.Pkt p : ps) if (p.dport() == port && p.data().length > 0) segs.add("\"" + new String(p.data()) + "\"");
            System.out.println("    그 사이 실제로 간 데이터 패킷: " + segs + "  ← 패킷이 따로 가도 받는 쪽 버퍼에선 이어 붙은 바이트일 뿐");
        }
        try (ServerSocket ss = new ServerSocket(0, 50, LO); Socket c = new Socket(LO, ss.getLocalPort()); Socket s = ss.accept()) {
            byte[] big = new byte[1 << 20];
            Thread w = Thread.ofPlatform().start(() -> { try { c.getOutputStream().write(big); c.shutdownOutput(); } catch (IOException e) { throw new UncheckedIOException(e); } });
            int reads = 0, total = 0, n;
            byte[] buf = new byte[64 * 1024];
            TreeSet<Integer> sizes = new TreeSet<>();
            while ((n = s.getInputStream().read(buf)) != -1) { reads++; total += n; sizes.add(n); }
            w.join();
            System.out.println("  write 1번(1,048,576바이트) → read " + (reads > 1 ? "여러 번" : "1번") + "으로 합계 " + total + "바이트 (한 번에 읽은 크기 " + sizes.first() + "~" + sizes.last() + ")");
        }
        try (ServerSocket ss = new ServerSocket(0, 50, LO); Socket c = new Socket(LO, ss.getLocalPort()); Socket s = ss.accept()) {
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(c.getOutputStream()));
            for (String m : List.of("안녕", "", "세 번째 메시지")) {
                byte[] b = m.getBytes(StandardCharsets.UTF_8);
                out.writeInt(b.length);
                out.write(b);
            }
            out.flush();
            DataInputStream in = new DataInputStream(s.getInputStream());
            List<String> got = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                byte[] b = new byte[in.readInt()];
                in.readFully(b);
                got.add("\"" + new String(b, StandardCharsets.UTF_8) + "\"(" + b.length + ")");
            }
            System.out.println("  길이 접두(4바이트 길이 + 내용)로 경계를 만들면 → " + got);
        }
    }

    // ④ ------------------------------------------------------------------
    static void halfClose() throws Exception {
        System.out.println("\n④ 반쯤 닫기 — shutdownOutput()");
        try (ServerSocket ss = new ServerSocket(0, 50, LO); Socket c = new Socket(LO, ss.getLocalPort()); Socket s = ss.accept()) {
            c.getOutputStream().write("주문 3건".getBytes(StandardCharsets.UTF_8));
            c.shutdownOutput();                                     // FIN만 보냄 — 읽기는 계속
            byte[] req = s.getInputStream().readAllBytes();         // -1(FIN)까지 읽어야 끝나요
            s.getOutputStream().write(("받음 " + req.length + "바이트").getBytes(StandardCharsets.UTF_8));
            s.close();
            String resp = new String(c.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            System.out.println("  서버가 FIN까지 읽은 요청 \"" + new String(req, StandardCharsets.UTF_8) + "\" → 응답 \"" + resp + "\"  (클라 isOutputShutdown=" + c.isOutputShutdown() + ", isClosed=" + c.isClosed() + ")");
            try { c.getOutputStream().write(1); } catch (SocketException e) { System.out.println("  닫은 쪽으로 다시 쓰면 → " + e.getMessage()); }
        }
    }

    // ⑤ ------------------------------------------------------------------
    static void errors() throws Exception {
        System.out.println("\n⑤ 오류 사전");
        int dead;
        try (ServerSocket tmp = new ServerSocket(0, 50, LO)) { dead = tmp.getLocalPort(); }
        MiniDump d0 = MiniDump.start(Set.of(dead));
        try (Socket c = new Socket(LO, dead)) {
        } catch (ConnectException e) {
            System.out.println("  a. 아무도 없는 포트에 연결 → " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        for (MiniDump.Pkt p : d0.stop()) System.out.println("       " + (p.dport() == dead ? "클라→서버 " : "서버→클라 ") + p.flagText());

        try (ServerSocket ss = new ServerSocket(0, 50, LO); Socket c = new Socket(LO, ss.getLocalPort()); Socket s = ss.accept()) {
            c.setSoTimeout(300);
            long t0 = System.nanoTime();
            try { c.getInputStream().read(); } catch (SocketTimeoutException e) {
                System.out.printf("  b. 응답 없는 서버, soTimeout 300ms → %s: %s (%.0f ms), 그 뒤 isClosed=%s%n", e.getClass().getSimpleName(), e.getMessage(), (System.nanoTime() - t0) / 1e6, c.isClosed());
            }
            s.getOutputStream().write("late".getBytes());
            System.out.println("     늦게 온 응답도 같은 소켓으로 읽힘: \"" + new String(c.getInputStream().readNBytes(4)) + "\"");
        }

        try (ServerSocket ss = new ServerSocket(0, 50, LO)) {
            int port = ss.getLocalPort();
            MiniDump d = MiniDump.start(Set.of(port));
            try (Socket c = new Socket(LO, port)) {
                Socket s = ss.accept();
                c.getOutputStream().write("읽지 않을 데이터".getBytes(StandardCharsets.UTF_8));
                Thread.sleep(50);
                s.close();                                          // 받기 버퍼에 안 읽은 데이터가 남은 채로 닫음
                Thread.sleep(50);
                String r1 = String.valueOf(c.getInputStream().read());
                String r2;
                try { c.getOutputStream().write(1); r2 = "성공"; } catch (SocketException e) { r2 = e.getMessage(); }
                System.out.println("  c. 상대가 안 읽은 데이터를 두고 close → 내 read = " + r1 + ", 그다음 write → " + r2);
            }
            System.out.println("       서버가 보낸 것: " + flagsFrom(d.stop(), port));
        }

        try (ServerSocket ss = new ServerSocket(0, 50, LO)) {
            int port = ss.getLocalPort();
            MiniDump d = MiniDump.start(Set.of(port));
            try (Socket c = new Socket(LO, port)) {
                ss.accept().close();                                // 바로 닫음 → FIN
                Thread.sleep(50);
                List<String> r = new ArrayList<>();
                for (int i = 1; i <= 3; i++) {
                    try { c.getOutputStream().write(("x" + i).getBytes()); r.add(i + "번째 write 성공"); }
                    catch (SocketException e) { r.add(i + "번째 write → " + e.getMessage()); }
                    Thread.sleep(50);
                }
                System.out.println("  d. 닫힌 상대에게 계속 쓰기 → " + String.join(" / ", r));
            }
            System.out.println("       서버가 보낸 것: " + flagsFrom(d.stop(), port));
        }

        try (ServerSocket ss = new ServerSocket(0, 50, LO)) {
            int port = ss.getLocalPort();
            MiniDump d = MiniDump.start(Set.of(port));
            try (Socket c = new Socket(LO, port)) {
                Socket s = ss.accept();
                s.setSoLinger(true, 0);
                s.close();                                          // FIN 대신 RST
                Thread.sleep(50);
                try { System.out.println("  e. SO_LINGER 0으로 닫은 상대 → 내 read = " + c.getInputStream().read()); }
                catch (SocketException e) { System.out.println("  e. SO_LINGER 0으로 닫은 상대 → 내 read: " + e.getMessage() + ",  그 뒤 " + states(port) + " (TIME_WAIT 없음)"); }
            }
            System.out.println("       서버가 보낸 것: " + flagsFrom(d.stop(), port));
        }
    }

    // ⑥ ------------------------------------------------------------------
    static void nagle() throws Exception {
        System.out.println("\n⑥ Nagle + 지연 ACK — write(2바이트) write(2바이트) read(4바이트) 왕복 40번");
        for (boolean noDelay : new boolean[] { false, true }) {
            try (ServerSocket ss = new ServerSocket(0, 50, LO); Socket c = new Socket(LO, ss.getLocalPort()); Socket s = ss.accept()) {
                c.setTcpNoDelay(noDelay);
                Thread echo = Thread.ofPlatform().start(() -> {
                    try { InputStream in = s.getInputStream(); OutputStream out = s.getOutputStream(); byte[] b;
                        while ((b = in.readNBytes(4)).length == 4) out.write(b);
                    } catch (IOException e) { }
                });
                OutputStream out = c.getOutputStream(); InputStream in = c.getInputStream();
                double[] ms = new double[40];
                for (int i = 0; i < 40; i++) {
                    long t0 = System.nanoTime();
                    out.write(new byte[] { 1, 2 });
                    out.write(new byte[] { 3, 4 });
                    in.readNBytes(4);
                    ms[i] = (System.nanoTime() - t0) / 1e6;
                }
                c.shutdownOutput();
                echo.join();
                Arrays.sort(ms);
                System.out.printf("  TCP_NODELAY=%-5s 중앙값 %6.2f ms, 최대 %6.2f ms%n", noDelay, ms[20], ms[39]);
            }
        }
    }

    // ⑦ ------------------------------------------------------------------
    static void timeWait() throws Exception {
        System.out.println("\n⑦ 누가 TIME_WAIT를 갖나");
        for (boolean clientFirst : new boolean[] { true, false }) {
            try (ServerSocket ss = new ServerSocket(0, 50, LO)) {
                int port = ss.getLocalPort();
                Socket c = new Socket(LO, port);
                Socket s = ss.accept();
                if (clientFirst) { c.close(); s.getInputStream().read(); s.close(); }
                else { s.close(); c.getInputStream().read(); c.close(); }
                Thread.sleep(50);
                System.out.println("  " + (clientFirst ? "클라가 먼저 close" : "서버가 먼저 close") + " → " + states(port));
            }
        }
        try (ServerSocket ss = new ServerSocket()) {
            System.out.println("  ServerSocket의 SO_REUSEADDR 기본값 = " + ss.getReuseAddress() + "  (TIME_WAIT가 남아도 같은 포트로 다시 리슨할 수 있게)");
        }
    }

    // 도우미 ---------------------------------------------------------------
    static final String[] ST = { "", "ESTABLISHED", "SYN_SENT", "SYN_RECV", "FIN_WAIT1", "FIN_WAIT2", "TIME_WAIT", "CLOSE", "CLOSE_WAIT", "LAST_ACK", "LISTEN", "CLOSING" };

    /** /proc/net/tcp에서 이 포트가 낀 줄을 "서버 …, 클라 …"로 정리해요. */
    static String states(int port) throws IOException {
        List<String> server = new ArrayList<>(), client = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of("/proc/net/tcp"))) {
            String[] f = line.trim().split("\\s+");
            if (!f[1].contains(":") || f[0].equals("sl")) continue;
            int lp = Integer.parseInt(f[1].split(":")[1], 16), rp = Integer.parseInt(f[2].split(":")[1], 16);
            String st = ST[Integer.parseInt(f[3], 16)];
            if (lp == port) server.add(st); else if (rp == port) client.add(st);
        }
        Collections.sort(server);
        return "서버 쪽 " + (server.isEmpty() ? "-" : String.join("+", server)) + " · 클라 쪽 " + (client.isEmpty() ? "-" : String.join("+", client));
    }

    static String flagsFrom(List<MiniDump.Pkt> ps, int port) {
        List<String> out = new ArrayList<>();
        for (MiniDump.Pkt p : ps) if (p.sport() == port && !(p.has(MiniDump.SYN))) out.add(p.flagText());
        return out.toString();
    }

    static void printPackets(List<MiniDump.Pkt> ps, int port) {
        long cIsn = 0, sIsn = 0;
        for (MiniDump.Pkt p : ps) {
            if (p.has(MiniDump.SYN) && !p.has(MiniDump.ACK)) cIsn = p.seq();
            if (p.has(MiniDump.SYN) && p.has(MiniDump.ACK)) sIsn = p.seq();
        }
        System.out.println("   #  방향       플래그     seq  ack  데이터  창(window)  비고");
        int n = 0;
        for (MiniDump.Pkt p : ps) {
            boolean up = p.dport() == port;
            long seq = p.seq() - (up ? cIsn : sIsn), ack = p.has(MiniDump.ACK) ? p.ack() - (up ? sIsn : cIsn) : 0;
            String note = p.data().length > 0 ? "\"" + new String(p.data()) + "\"" : p.mss() > 0 ? "MSS " + p.mss() : "";
            System.out.printf("  %2d  %s  %-9s  %3d  %3s  %4d   %8d    %s%n", ++n, up ? "클라→서버" : "서버→클라", p.flagText(), seq, p.has(MiniDump.ACK) ? String.valueOf(ack) : "-", p.data().length, p.win(), note);
        }
    }
}

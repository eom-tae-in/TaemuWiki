import java.io.*;
import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import com.sun.net.httpserver.HttpServer;

/**
 * 22-01 네트워크 기초 한 장 — 실습
 *   ① 네트워크 인터페이스와 MTU   ② 포트: 0번 바인딩과 임시 포트 범위, 같은 포트 두 번
 *   ③ 층 쌓기: FFM으로 연 AF_PACKET 소켓으로 lo의 패킷을 직접 캡처해 이더넷·IP·TCP/UDP 헤더 크기를 잼
 *   ④ HTTP는 TCP 위의 글자: 손으로 쓴 요청과 날것의 응답
 * 실행: 리눅스 root 권한 필요(③의 패킷 소켓)
 *   java --enable-native-access=ALL-UNNAMED -Dstdout.encoding=UTF-8 NetBasicsLab.java
 */
public class NetBasicsLab {
    public static void main(String[] args) throws Exception {
        interfaces();
        ports();
        capture();
        rawHttp();
    }

    // ① ------------------------------------------------------------------
    static void interfaces() throws Exception {
        System.out.println("① 네트워크 인터페이스");
        List<NetworkInterface> all = Collections.list(NetworkInterface.getNetworkInterfaces());
        for (NetworkInterface ni : all) {
            List<String> addrs = new ArrayList<>();
            for (InterfaceAddress ia : ni.getInterfaceAddresses())
                addrs.add((ia.getAddress() instanceof Inet4Address ? "IPv4 " : "IPv6 ") + "/" + ia.getNetworkPrefixLength());
            System.out.printf("  %-5s up=%-5s loopback=%-5s MTU=%-6d 주소 %s%n", ni.getName(), ni.isUp(), ni.isLoopback(), ni.getMTU(), addrs);
        }
        System.out.println("  localhost → " + Arrays.toString(InetAddress.getAllByName("localhost")));
        System.out.println("  루프백 주소 " + InetAddress.getLoopbackAddress() + ", 127.0.0.1 루프백? " + InetAddress.getByName("127.0.0.1").isLoopbackAddress()
                + ", 127.8.9.10 루프백? " + InetAddress.getByName("127.8.9.10").isLoopbackAddress());
    }

    // ② ------------------------------------------------------------------
    static void ports() throws Exception {
        System.out.println("\n② 포트");
        String range;   // /proc 파일은 크기가 0으로 보여서 readString 대신 스트림으로 끝까지 읽어요
        try (InputStream in = Files.newInputStream(Path.of("/proc/sys/net/ipv4/ip_local_port_range"))) { range = new String(in.readAllBytes()).trim().replace('\t', '~'); }
        try (ServerSocket a = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            int p = a.getLocalPort();
            System.out.println("  0번으로 열면 운영체제가 고른 포트: " + p + " (임시 포트 범위 " + range + ")");
            try (ServerSocket b = new ServerSocket(p, 50, InetAddress.getLoopbackAddress())) {
                System.out.println("  같은 포트 두 번: 열렸어요?!");
            } catch (BindException e) {
                System.out.println("  같은 포트를 또 열면 → BindException: " + e.getMessage());
            }
            try (Socket c = new Socket(InetAddress.getLoopbackAddress(), p); Socket s = a.accept()) {
                System.out.println("  연결 하나 = (클라 " + c.getLocalAddress().getHostAddress() + ":" + c.getLocalPort() + ", 서버 "
                        + c.getInetAddress().getHostAddress() + ":" + c.getPort() + ") — 클라 쪽 포트도 임시 포트에서 골라요");
                System.out.println("  서버 소켓이 본 상대 = " + s.getRemoteSocketAddress() + ", 받은 소켓의 내 포트 = " + s.getLocalPort() + " (리슨 포트와 같아요)");
            }
        }
    }

    // ③ ------------------------------------------------------------------
    static void capture() throws Exception {
        System.out.println("\n③ 층 쌓기 — lo에서 직접 잡은 패킷 (FFM + AF_PACKET)");
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
             DatagramSocket udpServer = new DatagramSocket(new InetSocketAddress("127.0.0.1", 0))) {
            int tcpPort = server.getLocalPort(), udpPort = udpServer.getLocalPort();
            Sniffer sn = new Sniffer(Set.of(tcpPort, udpPort));
            Thread t = Thread.ofPlatform().start(sn);
            Thread.sleep(100);

            Thread srv = Thread.ofPlatform().start(() -> {
                try (Socket s = server.accept()) {
                    byte[] b = s.getInputStream().readNBytes(2);
                    s.getOutputStream().write("ok".getBytes());
                    s.getInputStream().read();          // 클라가 닫을 때까지(-1) 기다렸다가 닫아요
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
            try (Socket c = new Socket("127.0.0.1", tcpPort)) {
                c.getOutputStream().write("hi".getBytes());
                c.getInputStream().readNBytes(2);
            }
            srv.join();
            try (DatagramSocket u = new DatagramSocket()) {
                u.send(new DatagramPacket("hi".getBytes(), 2, InetAddress.getByName("127.0.0.1"), udpPort));
            }
            byte[] buf = new byte[100];
            udpServer.receive(new DatagramPacket(buf, buf.length));
            Thread.sleep(300);
            sn.stop = true;
            t.join();

            System.out.println("  TCP 서버 포트 " + tcpPort + ", UDP 서버 포트 " + udpPort);
            System.out.println("   #  방향       종류  플래그        이더넷+IP+전송 = 헤더  데이터  합계   비고");
            int n = 0;
            for (byte[] p : sn.packets) System.out.println(describe(++n, p, tcpPort, udpPort));
        }
    }

    static String describe(int n, byte[] p, int tcpPort, int udpPort) {
        int ihl = (p[14] & 0x0f) * 4, proto = p[23] & 0xff, l4 = 14 + ihl;
        int sport = u16(p, l4), dport = u16(p, l4 + 2);
        boolean toServer = dport == tcpPort || dport == udpPort;
        String dir = toServer ? "클라→서버" : "서버→클라";
        if (proto == 6) {
            int thl = ((p[l4 + 12] & 0xff) >> 4) * 4, fl = p[l4 + 13] & 0xff;
            List<String> f = new ArrayList<>();
            if ((fl & 2) != 0) f.add("SYN");
            if ((fl & 1) != 0) f.add("FIN");
            if ((fl & 4) != 0) f.add("RST");
            if ((fl & 8) != 0) f.add("PSH");
            if ((fl & 16) != 0) f.add("ACK");
            int data = p.length - l4 - thl;
            String note = data > 0 ? "\"" + new String(p, l4 + thl, data) + "\"" : "";
            if ((fl & 2) != 0) note = "MSS " + mss(p, l4, thl) + ", 목적지 포트 바이트 " + String.format("%02x %02x", p[l4 + 2], p[l4 + 3]);
            return String.format("  %2d  %s  TCP   %-12s  14+%d+%d = %d     %3d    %3d    %s", n, dir, String.join(",", f), ihl, thl, 14 + ihl + thl, data, p.length, note);
        }
        int data = p.length - l4 - 8;
        return String.format("  %2d  %s  UDP   %-12s  14+%d+8 = %d      %3d    %3d    \"%s\"", n, dir, "-", ihl, 14 + ihl + 8, data, p.length, new String(p, l4 + 8, data));
    }

    static int mss(byte[] p, int l4, int thl) {
        for (int i = l4 + 20; i < l4 + thl; ) {
            int kind = p[i] & 0xff;
            if (kind == 0) break;
            if (kind == 1) { i++; continue; }
            if (kind == 2) return u16(p, i + 2);
            i += p[i + 1] & 0xff;
        }
        return -1;
    }

    static int u16(byte[] b, int i) { return ((b[i] & 0xff) << 8) | (b[i + 1] & 0xff); }

    /** AF_PACKET 원시 소켓으로 lo의 패킷을 읽어요. tcpdump가 하는 일의 가장 작은 판이에요. */
    static class Sniffer implements Runnable {
        static final Linker L = Linker.nativeLinker();
        static final SymbolLookup C = L.defaultLookup();
        static MethodHandle h(String name, FunctionDescriptor d) { return L.downcallHandle(C.find(name).orElseThrow(), d); }
        static final ValueLayout.OfInt I = ValueLayout.JAVA_INT;
        static final MethodHandle SOCKET = h("socket", FunctionDescriptor.of(I, I, I, I));
        static final MethodHandle BIND = h("bind", FunctionDescriptor.of(I, I, ValueLayout.ADDRESS, I));
        static final MethodHandle SETSOCKOPT = h("setsockopt", FunctionDescriptor.of(I, I, I, I, ValueLayout.ADDRESS, I));
        static final MethodHandle RECVFROM = h("recvfrom", FunctionDescriptor.of(ValueLayout.JAVA_LONG, I, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, I, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        static final MethodHandle CLOSE = h("close", FunctionDescriptor.of(I, I));
        static final MethodHandle IFINDEX = h("if_nametoindex", FunctionDescriptor.of(I, ValueLayout.ADDRESS));
        static final int AF_PACKET = 17, SOCK_RAW = 3, ETH_P_ALL_BE = 0x0300, PACKET_OUTGOING = 4;

        final Set<Integer> ports;
        final List<byte[]> packets = Collections.synchronizedList(new ArrayList<>());
        volatile boolean stop;
        Sniffer(Set<Integer> ports) { this.ports = ports; }

        public void run() {
            try (Arena arena = Arena.ofConfined()) {
                int fd = (int) SOCKET.invokeExact(AF_PACKET, SOCK_RAW, ETH_P_ALL_BE);
                if (fd < 0) throw new IllegalStateException("socket 실패 — root 권한이 필요해요");
                MemorySegment tv = arena.allocate(16);                          // struct timeval { 0초, 200000마이크로초 }
                tv.set(ValueLayout.JAVA_LONG, 8, 200_000);
                int r = (int) SETSOCKOPT.invokeExact(fd, 1, 20, tv, 16);        // SOL_SOCKET, SO_RCVTIMEO
                MemorySegment sll = arena.allocate(20);                         // struct sockaddr_ll
                sll.set(ValueLayout.JAVA_SHORT, 0, (short) AF_PACKET);
                sll.set(ValueLayout.JAVA_SHORT, 2, (short) ETH_P_ALL_BE);
                sll.set(I, 4, (int) IFINDEX.invokeExact(arena.allocateFrom("lo")));
                r = (int) BIND.invokeExact(fd, sll, 20);
                MemorySegment buf = arena.allocate(65536), from = arena.allocate(20), fromLen = arena.allocate(4);
                while (!stop) {
                    fromLen.set(I, 0, 20);
                    long n = (long) RECVFROM.invokeExact(fd, buf, 65536L, 0, from, fromLen);
                    if (n <= 0) continue;                                        // 시간 초과(EAGAIN)면 다시
                    if ((from.get(ValueLayout.JAVA_BYTE, 10) & 0xff) == PACKET_OUTGOING) continue;  // lo는 나가는 쪽·들어오는 쪽 두 번 보여서 한쪽만
                    byte[] p = buf.asSlice(0, n).toArray(ValueLayout.JAVA_BYTE);
                    if (p.length < 34 || p[12] != 0x08 || p[13] != 0x00) continue;               // IPv4만
                    int l4 = 14 + (p[14] & 0x0f) * 4, proto = p[23] & 0xff;
                    if (proto != 6 && proto != 17) continue;
                    if (ports.contains(u16(p, l4)) || ports.contains(u16(p, l4 + 2))) packets.add(p);
                }
                r = (int) CLOSE.invokeExact(fd);
            } catch (Throwable e) { throw new RuntimeException(e); }
        }
    }

    // ④ ------------------------------------------------------------------
    static void rawHttp() throws Exception {
        System.out.println("\n④ HTTP는 TCP 위의 글자 — 손으로 쓴 요청");
        HttpServer srv = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        srv.createContext("/hello", ex -> {
            byte[] body = "안녕".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        srv.start();
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), srv.getAddress().getPort())) {
            String req = "GET /hello HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n";
            s.getOutputStream().write(req.getBytes(StandardCharsets.US_ASCII));
            byte[] resp = s.getInputStream().readAllBytes();
            int split = indexOf(resp, "\r\n\r\n".getBytes()) + 4;
            System.out.println("  보낸 요청 " + req.length() + "바이트:");
            for (String line : req.split("\r\n", -1)) if (!line.isEmpty()) System.out.println("    " + line + "↵");
            System.out.println("    ↵   ← 빈 줄 = 헤더 끝");
            System.out.println("  받은 응답 " + resp.length + "바이트 = 헤더 " + split + " + 본문 " + (resp.length - split) + ":");
            String head = new String(resp, 0, split, StandardCharsets.US_ASCII);
            for (String line : head.split("\r\n")) {
                if (line.isEmpty()) continue;
                System.out.println("    " + (line.startsWith("Date:") ? "Date: (실행 시각)" : line) + "↵");
            }
            System.out.println("    ↵");
            System.out.println("    " + new String(resp, split, resp.length - split, StandardCharsets.UTF_8) + "   ← 본문 바이트 " + HexFormat.ofDelimiter(" ").formatHex(resp, split, resp.length));
        } finally {
            srv.stop(0);
        }
    }

    static int indexOf(byte[] a, byte[] b) {
        outer:
        for (int i = 0; i + b.length <= a.length; i++) {
            for (int j = 0; j < b.length; j++) if (a[i + j] != b[j]) continue outer;
            return i;
        }
        return -1;
    }
}

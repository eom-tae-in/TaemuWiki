import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.naming.directory.*;

/**
 * 22-03 UDP와 DatagramSocket — 실습 (같은 폴더의 MiniDump.java를 함께 써요)
 *   ① 메시지 경계가 지켜짐(패킷 = 메시지)   ② 받는 버퍼가 작으면 잘려서 사라짐   ③ 최대 크기 65507
 *   ④ 받기 버퍼가 넘치면 루프백에서도 버려짐(/proc/net/snmp)   ⑤ connect()한 UDP와 ICMP 포트 도달 불가
 *   ⑥ 신뢰성은 응용이: 순서 번호 + ACK + 재전송(3번째마다 버리는 중계기)   ⑦ DNS: JDK의 JNDI DNS 클라이언트 ↔ 손으로 만든 DNS 서버
 * 실행: 리눅스 root(①의 캡처)   java --enable-native-access=ALL-UNNAMED -Dstdout.encoding=UTF-8 UdpLab.java
 */
public class UdpLab {
    static final InetAddress LO;
    static { try { LO = InetAddress.getByName("127.0.0.1"); } catch (UnknownHostException e) { throw new ExceptionInInitializerError(e); } }

    public static void main(String[] args) throws Exception {
        boundaries();
        truncation();
        maxSize();
        overflow();
        connected();
        reliable();
        dns();
    }

    // ① ------------------------------------------------------------------
    static void boundaries() throws Exception {
        System.out.println("① 메시지 경계가 지켜져요");
        try (DatagramSocket server = new DatagramSocket(new InetSocketAddress(LO, 0)); DatagramSocket client = new DatagramSocket()) {
            int port = server.getLocalPort();
            MiniDump d = MiniDump.start(Set.of(port));
            for (String m : List.of("A", "BB", "CCC")) client.send(new DatagramPacket(m.getBytes(), m.length(), LO, port));
            Thread.sleep(100);
            byte[] buf = new byte[100];
            List<String> got = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                server.receive(p);
                got.add("\"" + new String(p.getData(), 0, p.getLength()) + "\"(" + p.getLength() + ", 보낸 곳 :" + (p.getPort() == client.getLocalPort() ? "클라" : "?") + ")");
            }
            System.out.println("  send 3번(\"A\",\"BB\",\"CCC\"), 서버가 늦게 receive 3번 → " + got);
            List<String> pk = new ArrayList<>();
            for (MiniDump.Pkt p : d.stop()) pk.add("UDP " + p.data().length + "바이트(전체 " + p.total() + ")");
            System.out.println("  실제 패킷: " + pk + "  ← 연결·확인 패킷 없음");
        }
    }

    // ② ------------------------------------------------------------------
    static void truncation() throws Exception {
        System.out.println("\n② 받는 버퍼가 작으면");
        try (DatagramSocket server = new DatagramSocket(new InetSocketAddress(LO, 0)); DatagramSocket client = new DatagramSocket()) {
            byte[] msg = "0123456789".getBytes();
            client.send(new DatagramPacket(msg, msg.length, LO, server.getLocalPort()));
            client.send(new DatagramPacket("next".getBytes(), 4, LO, server.getLocalPort()));
            DatagramPacket small = new DatagramPacket(new byte[4], 4);
            server.receive(small);
            DatagramPacket next = new DatagramPacket(new byte[100], 100);
            server.receive(next);
            System.out.println("  10바이트를 4바이트 버퍼로 받으면 → \"" + new String(small.getData(), 0, small.getLength()) + "\"(" + small.getLength() + "), 다음 receive는 \"" + new String(next.getData(), 0, next.getLength()) + "\" — 나머지 6바이트는 예외도 없이 사라짐");
        }
    }

    // ③ ------------------------------------------------------------------
    static void maxSize() throws Exception {
        System.out.println("\n③ 데이터그램 하나의 최대 크기");
        try (DatagramSocket server = new DatagramSocket(new InetSocketAddress(LO, 0)); DatagramSocket client = new DatagramSocket()) {
            System.out.println("  보내기·받기 버퍼 기본값 = " + client.getSendBufferSize() + " / " + server.getReceiveBufferSize() + "바이트");
            for (int size : new int[] { 65507, 65508 }) {
                try {
                    client.send(new DatagramPacket(new byte[size], size, LO, server.getLocalPort()));
                    DatagramPacket p = new DatagramPacket(new byte[70000], 70000);
                    server.receive(p);
                    System.out.println("  " + size + "바이트 → 받음 " + p.getLength() + "바이트 (= 65535 − IP 헤더 20 − UDP 헤더 8)");
                } catch (IOException e) {
                    System.out.println("  " + size + "바이트 → " + e.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        }
    }

    // ④ ------------------------------------------------------------------
    static void overflow() throws Exception {
        System.out.println("\n④ 받기 버퍼가 넘치면 — 같은 기계 안에서도 버려져요");
        try (DatagramSocket server = new DatagramSocket(new InetSocketAddress(LO, 0)); DatagramSocket client = new DatagramSocket()) {
            server.setReceiveBufferSize(64 * 1024);
            long before = snmp("RcvbufErrors");
            byte[] msg = new byte[1000];
            for (int i = 0; i < 2000; i++) {
                ByteBuffer.wrap(msg).putInt(i);
                client.send(new DatagramPacket(msg, msg.length, LO, server.getLocalPort()));
            }
            server.setSoTimeout(200);
            int got = 0, lastSeq = -1;
            boolean ordered = true;
            DatagramPacket p = new DatagramPacket(new byte[2000], 2000);
            try {
                while (true) {
                    server.receive(p);
                    int seq = ByteBuffer.wrap(p.getData()).getInt();
                    if (seq < lastSeq) ordered = false;
                    lastSeq = seq;
                    got++;
                }
            } catch (SocketTimeoutException done) { }
            long dropped = snmp("RcvbufErrors") - before;
            System.out.println("  받기 버퍼 요청 64KB(실제 " + server.getReceiveBufferSize() + "), 1000바이트 × 2000개를 읽지 않고 받기만 → 받은 것 " + got + "개, 버려짐 " + (2000 - got) + "개");
            System.out.println("  커널 카운터 /proc/net/snmp Udp RcvbufErrors 증가 = " + dropped + (dropped == 2000 - got ? " (버려진 수와 같음)" : "") + ", 보낸 쪽 send()는 모두 성공, 받은 것의 순서는 " + (ordered ? "그대로" : "뒤섞임"));
        }
    }

    static long snmp(String field) throws IOException {
        List<String> lines = Files.readAllLines(Path.of("/proc/net/snmp"));
        for (int i = 0; i < lines.size() - 1; i++) {
            if (lines.get(i).startsWith("Udp:") && lines.get(i + 1).startsWith("Udp:")) {
                List<String> names = Arrays.asList(lines.get(i).split("\\s+")), vals = Arrays.asList(lines.get(i + 1).split("\\s+"));
                return Long.parseLong(vals.get(names.indexOf(field)));
            }
        }
        return -1;
    }

    // ⑤ ------------------------------------------------------------------
    static void connected() throws Exception {
        System.out.println("\n⑤ 아무도 없는 포트로 보내면");
        int dead;
        try (DatagramSocket tmp = new DatagramSocket(new InetSocketAddress(LO, 0))) { dead = tmp.getLocalPort(); }
        try (DatagramSocket s = new DatagramSocket()) {
            s.setSoTimeout(300);
            s.send(new DatagramPacket("hi".getBytes(), 2, LO, dead));
            try { s.receive(new DatagramPacket(new byte[10], 10)); }
            catch (IOException e) { System.out.println("  연결 안 한 소켓: send 성공 → receive " + e.getClass().getSimpleName() + ": " + e.getMessage() + "  (거절 소식을 받을 길이 없음)"); }
        }
        try (DatagramSocket s = new DatagramSocket()) {
            s.setSoTimeout(300);
            s.connect(LO, dead);
            System.out.println("  connect() 뒤 isConnected=" + s.isConnected() + " — 패킷은 하나도 안 감, 상대 주소만 기억");
            s.send(new DatagramPacket("hi".getBytes(), 2));
            try { s.receive(new DatagramPacket(new byte[10], 10)); }
            catch (IOException e) { System.out.println("  connect()한 소켓: send 성공 → receive " + e.getClass().getSimpleName() + "  (ICMP 포트 도달 불가가 전달됨)"); }
        }
    }

    // ⑥ ------------------------------------------------------------------
    static void reliable() throws Exception {
        System.out.println("\n⑥ 신뢰성은 응용이 — 순서 번호 + ACK + 재전송 (중계기가 지나가는 3번째·7번째 패킷을 버림)");
        try (DatagramSocket server = new DatagramSocket(new InetSocketAddress(LO, 0));
             DatagramSocket relay = new DatagramSocket(new InetSocketAddress(LO, 0));
             DatagramSocket client = new DatagramSocket(new InetSocketAddress(LO, 0))) {
            List<String> log = Collections.synchronizedList(new ArrayList<>());
            Thread r = Thread.ofPlatform().daemon().start(() -> {       // 클라 ↔ 서버 사이에서 3번째·7번째 패킷을 버리는 중계기
                byte[] b = new byte[100];
                int n = 0;
                try {
                    while (true) {
                        DatagramPacket p = new DatagramPacket(b, b.length);
                        relay.receive(p);
                        boolean fromClient = p.getPort() == client.getLocalPort();
                        String what = new String(b, 0, p.getLength());
                        if (++n == 3 || n == 7) { log.add("    중계기: " + what + " 버림"); continue; }
                        relay.send(new DatagramPacket(b, p.getLength(), LO, fromClient ? server.getLocalPort() : client.getLocalPort()));
                    }
                } catch (IOException e) { }
            });
            Thread sv = Thread.ofPlatform().daemon().start(() -> {      // 서버: 받은 순서 번호에 ACK, 중복은 버리고 ACK만
                byte[] b = new byte[100];
                int expect = 0;
                try {
                    while (true) {
                        DatagramPacket p = new DatagramPacket(b, b.length);
                        server.receive(p);
                        String[] f = new String(b, 0, p.getLength()).split(":", 2);
                        int seq = Integer.parseInt(f[0].substring(3));
                        if (seq == expect) { log.add("    서버: #" + seq + " \"" + f[1] + "\" 처리"); expect++; }
                        else log.add("    서버: #" + seq + " 중복 → 처리 안 하고 ACK만");
                        byte[] ack = ("ACK" + seq).getBytes();
                        server.send(new DatagramPacket(ack, ack.length, LO, relay.getLocalPort()));
                    }
                } catch (IOException e) { }
            });
            client.setSoTimeout(100);
            int sends = 0;
            for (int seq = 0; seq < 4; seq++) {
                byte[] msg = ("SEQ" + seq + ":주문" + (seq + 1)).getBytes(StandardCharsets.UTF_8);
                while (true) {
                    log.add("  클라: #" + seq + " 보냄");
                    client.send(new DatagramPacket(msg, msg.length, LO, relay.getLocalPort()));
                    sends++;
                    try {
                        DatagramPacket p = new DatagramPacket(new byte[20], 20);
                        client.receive(p);
                        String a = new String(p.getData(), 0, p.getLength());
                        if (a.equals("ACK" + seq)) { log.add("  클라: " + a + " 받음"); break; }
                    } catch (SocketTimeoutException e) { log.add("  클라: 100ms 동안 ACK 없음 → 재전송"); }
                }
            }
            Thread.sleep(50);
            for (String l : log) System.out.println(l);
            System.out.println("  메시지 4개를 보내는 데 send " + sends + "번");
        }
    }

    // ⑦ ------------------------------------------------------------------
    static void dns() throws Exception {
        System.out.println("\n⑦ DNS — JDK의 DNS 클라이언트(JNDI)가 손으로 만든 UDP DNS 서버에 물어요");
        try (DatagramSocket dnsServer = new DatagramSocket(new InetSocketAddress(LO, 0))) {
            List<String> seen = Collections.synchronizedList(new ArrayList<>());
            Thread t = Thread.ofPlatform().daemon().start(() -> {
                byte[] b = new byte[512];
                try {
                    while (true) {
                        DatagramPacket p = new DatagramPacket(b, b.length);
                        dnsServer.receive(p);
                        byte[] q = Arrays.copyOf(b, p.getLength());
                        String name = qname(q);
                        int qtype = ((q[q.length - 4] & 0xff) << 8) | (q[q.length - 3] & 0xff);
                        seen.add("  서버가 받은 질문: " + q.length + "바이트, ID 0x" + String.format("%02x%02x", q[0], q[1]) + ", 이름 " + name + ", 종류 " + (qtype == 1 ? "A" : qtype));
                        byte[] r = answer(q, name.equals("shop.test") ? new byte[] { 10, 0, 0, 7 } : null);
                        dnsServer.send(new DatagramPacket(r, r.length, p.getSocketAddress()));
                        seen.add("  서버가 보낸 답: " + r.length + "바이트" + (name.equals("shop.test") ? " (A 10.0.0.7, TTL 300초)" : " (그런 이름 없음 NXDOMAIN)"));
                    }
                } catch (IOException e) { }
            });
            Hashtable<String, String> env = new Hashtable<>();
            env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
            env.put("java.naming.provider.url", "dns://127.0.0.1:" + dnsServer.getLocalPort());
            DirContext ctx = new InitialDirContext(env);
            Attributes a = ctx.getAttributes("shop.test", new String[] { "A" });
            Thread.sleep(50);
            seen.forEach(System.out::println);
            System.out.println("  클라이언트가 받은 결과: " + a.get("A"));
            seen.clear();
            try { ctx.getAttributes("nope.test", new String[] { "A" }); }
            catch (javax.naming.NameNotFoundException e) { Thread.sleep(50); seen.forEach(System.out::println); System.out.println("  클라이언트: " + e.getClass().getSimpleName()); }
            ctx.close();
        }
    }

    static String qname(byte[] q) {
        StringBuilder sb = new StringBuilder();
        for (int i = 12; q[i] != 0; i += (q[i] & 0xff) + 1) {
            if (sb.length() > 0) sb.append('.');
            sb.append(new String(q, i + 1, q[i] & 0xff, StandardCharsets.US_ASCII));
        }
        return sb.toString();
    }

    /** 질문을 그대로 돌려주며 답 하나를 붙여요. ip가 null이면 NXDOMAIN(RCODE 3). */
    static byte[] answer(byte[] q, byte[] ip) {
        ByteBuffer r = ByteBuffer.allocate(q.length + 16);
        r.put(q);
        r.put(2, (byte) (0x80 | (q[2] & 0x01) | 0x04));         // QR=1(응답), RD 그대로, AA=1(권위 있는 답)
        r.put(3, (byte) (ip == null ? 0x03 : 0x00));            // RCODE
        if (ip == null) return Arrays.copyOf(r.array(), q.length);
        r.putShort(6, (short) 1);                               // ANCOUNT = 1
        r.putShort((short) 0xC00C);                             // 이름 = 12바이트 위치의 질문 이름을 가리키는 포인터
        r.putShort((short) 1).putShort((short) 1);              // TYPE A, CLASS IN
        r.putInt(300);                                          // TTL 300초
        r.putShort((short) 4).put(ip);                          // 길이 4, IPv4 주소
        return r.array();
    }
}

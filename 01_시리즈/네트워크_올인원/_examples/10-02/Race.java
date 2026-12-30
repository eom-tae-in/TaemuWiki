import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;

/**
 * 같은 일을 TCP와 UDP로 해 보고 걸린 시간을 재요.
 *   java Race.java server <포트>                              TCP와 UDP를 같은 번호의 포트에서 함께 받아요
 *   java Race.java ask    <주소> <포트> tcp|udp|keep           한 번 묻고 답을 받기까지의 시간. keep은 맺어 둔 TCP 연결을 다시 써요
 *   java Race.java stream <주소> <포트> tcp|udp <개수> <간격 ms>  번호가 붙은 16바이트를 일정한 간격으로 보내요
 * 두 컨테이너가 같은 컴퓨터에서 도니 System.nanoTime()의 기준이 같아요. 서로 다른 컴퓨터에서는 이렇게 재면 안 돼요.
 */
public class Race {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("server")) { server(Integer.parseInt(a[1])); return; }
        var to = new InetSocketAddress(a[1], Integer.parseInt(a[2]));
        boolean tcp = a[3].equals("tcp");
        if (a[0].equals("ask") && a[3].equals("keep")) { keep(to); return; }
        if (a[0].equals("ask")) { ask(to, tcp); return; }
        int count = Integer.parseInt(a[4]), gap = Integer.parseInt(a[5]);
        if (tcp) try (var s = new Socket()) {
            s.setTcpNoDelay(true);                                          // 작은 글을 모으지 않게 해요 (Nagle 끄기)
            s.connect(to);
            for (int i = 1; i <= count; i++) { s.getOutputStream().write(message(i)); Thread.sleep(gap); }
        } else try (var s = new DatagramSocket()) {
            for (int i = 1; i <= count; i++) { s.send(new DatagramPacket(message(i), 16, to)); Thread.sleep(gap); }
        }
    }

    static byte[] message(long n) { return ByteBuffer.allocate(16).putLong(n).putLong(System.nanoTime()).array(); }

    static void ask(InetSocketAddress to, boolean tcp) throws Exception {
        for (int i = 0; i < 4; i++) {                                       // 처음 한 번은 준비 운동이라 버려요
            long t = System.nanoTime();
            if (tcp) try (var s = new Socket()) { s.connect(to); s.getOutputStream().write(message(-1)); s.getInputStream().readNBytes(16); }
            else try (var s = new DatagramSocket()) { s.setSoTimeout(1000); s.send(new DatagramPacket(message(-1), 16, to)); s.receive(new DatagramPacket(new byte[16], 16)); }
            if (i > 0) System.out.printf("%s %.1fms%n", tcp ? "TCP" : "UDP", (System.nanoTime() - t) / 1e6);
        }
    }

    static void keep(InetSocketAddress to) throws Exception {
        try (var s = new Socket()) {
            s.setTcpNoDelay(true);
            s.connect(to);
            for (int i = 0; i < 4; i++) {
                long t = System.nanoTime();
                s.getOutputStream().write(message(-1)); s.getInputStream().readNBytes(16);
                if (i > 0) System.out.printf("맺어 둔 TCP %.1fms%n", (System.nanoTime() - t) / 1e6);
            }
        }
    }

    static long first;                                                      // 첫 메시지를 보낸 시각

    static synchronized boolean got(String how, byte[] b) {
        long now = System.nanoTime(), n = ByteBuffer.wrap(b).getLong(), sent = ByteBuffer.wrap(b).getLong(8);
        if (n < 0) return true;                                             // 물음이면 그대로 돌려줘요
        if (n == 1) { first = sent; System.out.println("--- " + how); }
        System.out.printf("%d번: %3.0fms에 보냄, %3.0fms에 받음, 걸린 시간 %3.0fms%n", n, (sent - first) / 1e6, (now - first) / 1e6, (now - sent) / 1e6);
        return false;
    }

    static void server(int port) throws Exception {
        Thread.ofPlatform().start(() -> {
            try (var u = new DatagramSocket(port)) {
                while (true) { var p = new DatagramPacket(new byte[16], 16); u.receive(p); if (got("UDP", p.getData())) u.send(p); }
            } catch (IOException e) { throw new UncheckedIOException(e); }
        });
        try (var ss = new ServerSocket(port)) {
            System.out.println("TCP와 UDP 모두 " + port + "번에서 기다려요");
            while (true) { var s = ss.accept(); Thread.ofVirtual().start(() -> { try (s) { for (byte[] b; (b = s.getInputStream().readNBytes(16)).length == 16; ) if (got("TCP", b)) s.getOutputStream().write(b); } catch (IOException e) { } }); }
        }
    }
}

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.net.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** 붙어 있는 모두에게 글을 보내며 선을 지난 바이트, 패킷, CPU를 세요.
    java Push.java serve 손님수 글_바이트 1초에_몇_번 [초]      java Push.java join 주소 손님수 */
class Push {
    static final int PORT = 9090;

    static long net(String what) throws Exception { return Long.parseLong(Files.readString(Path.of("/sys/class/net/eth0/statistics/" + what)).strip()); }

    static String line(ByteBuffer b) { return new String(b.array(), 0, b.position()); }

    /** 서버가 보내는 WebSocket 글 하나. 125바이트까지는 헤더 2바이트, 65,535까지는 4바이트예요 */
    static ByteBuffer frame(int size) {
        var b = ByteBuffer.allocateDirect(size + 4).put((byte) 0x81);
        if (size < 126) b.put((byte) size); else b.put((byte) 126).putShort((short) size);
        for (int k = 0; k < size; k++) b.put((byte) ('a' + k % 26));
        return b.flip();
    }

    static void serve(int guests, int size, int times, int sec) throws Exception {
        var door = ServerSocketChannel.open().bind(new InetSocketAddress(PORT), 4096); var all = new ArrayList<SocketChannel>();
        System.out.println("손님 " + guests + "명을 기다려요");
        while (all.size() < guests) {
            var c = door.accept(); var in = ByteBuffer.allocate(1024); while (!line(in).endsWith("\r\n\r\n")) c.read(in);
            var key = line(in).lines().filter(s -> s.startsWith("Sec-WebSocket-Key: ")).findFirst().get().substring(19);
            var yes = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes()));
            c.write(ByteBuffer.wrap(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + yes + "\r\n\r\n").getBytes()));
            c.configureBlocking(false); c.setOption(StandardSocketOptions.TCP_NODELAY, true); all.add(c);
        }
        var os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean(); var f = frame(size); long sent = 0, stuck = 0;
        long[] was = null; long t0 = 0, total = (long) guests * times * (sec + 3), warm = (long) guests * times * 3, start = System.nanoTime();     // 처음 3초는 몸풀기라 안 세요
        for (long k = 0; k < total; k++) {
            if (k == warm) { was = new long[] {net("tx_bytes"), net("tx_packets"), net("rx_packets"), os.getProcessCpuTime()}; t0 = System.nanoTime(); }
            if (k % 50 == 0) { long wait = start + k * 1_000_000_000L / ((long) guests * times) - System.nanoTime(); if (wait > 0) Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000)); }
            f.rewind(); if (all.get((int) (k % guests)).write(f) < f.limit()) stuck++; if (k >= warm) sent++;
        }
        double took = (System.nanoTime() - t0) / 1e9; long cpu = os.getProcessCpuTime() - was[3]; Thread.sleep(200);
        System.out.printf("%,d바이트를 1초에 %d번씩, 1초에 모두 %,.0f번%n", size, times, sent / took);
        System.out.printf("  글 하나에: 선에서 %.0f바이트, CPU %.1f마이크로초, 나간 패킷 %.2f개, 들어온 패킷 %.2f개%n", (net("tx_bytes") - was[0]) / (double) sent, cpu / 1e3 / sent, (net("tx_packets") - was[1]) / (double) sent, (net("rx_packets") - was[2]) / (double) sent);
        System.out.printf("  손님 %,d명에게: 코어 하나의 %.0f%%  (10만 명이면 회선 %,.0fMbps)%n", guests, cpu / 1e7 / took, (net("tx_bytes") - was[0]) * 8.0 / sent * times * 100_000 / 1e6);
        if (stuck > 0) System.out.println("  다 못 넣은 글 " + stuck + "개"); System.exit(0);
    }

    static void join(String host, int guests) throws Exception {
        var sel = Selector.open(); var hi = ("GET / HTTP/1.1\r\nHost: " + host + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n\r\n").getBytes();
        for (int k = 0; k < guests; k++) { var c = SocketChannel.open(new InetSocketAddress(host, PORT)); c.write(ByteBuffer.wrap(hi)); c.configureBlocking(false); c.register(sel, SelectionKey.OP_READ); }
        var b = ByteBuffer.allocateDirect(1 << 16); int left = guests;
        while (left > 0) { sel.select(); for (var it = sel.selectedKeys().iterator(); it.hasNext(); ) { var key = it.next(); it.remove(); b.clear(); int n = -1; try { n = ((SocketChannel) key.channel()).read(b); } catch (java.io.IOException e) { } if (n < 0) { key.cancel(); key.channel().close(); left--; } } }
    }

    public static void main(String[] a) throws Exception {
        if (a[0].equals("serve")) serve(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]), a.length > 4 ? Integer.parseInt(a[4]) : 5); else join(a[1], Integer.parseInt(a[2]));
    }
}

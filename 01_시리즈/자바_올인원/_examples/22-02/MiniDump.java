import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.*;

/**
 * 아주 작은 tcpdump — FFM으로 리눅스 AF_PACKET 원시 소켓을 열어 lo의 IPv4 TCP/UDP 패킷을 읽어요(22-01과 같은 방식).
 * root 권한이 필요해요. 사용: var d = MiniDump.start(Set.of(포트...)); …; List<MiniDump.Pkt> ps = d.stop();
 */
public class MiniDump implements Runnable {
    public record Pkt(long nanos, int proto, int sport, int dport, long seq, long ack, int flags, int win, int ipHdr, int l4Hdr, int mss, byte[] data, int total) {
        public boolean has(int f) { return (flags & f) != 0; }
        public String flagText() {
            List<String> f = new ArrayList<>();
            if (has(SYN)) f.add("SYN");
            if (has(FIN)) f.add("FIN");
            if (has(RST)) f.add("RST");
            if (has(PSH)) f.add("PSH");
            if (has(ACK)) f.add("ACK");
            return String.join(",", f);
        }
    }
    public static final int FIN = 1, SYN = 2, RST = 4, PSH = 8, ACK = 16;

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

    private final Set<Integer> ports;
    private final List<Pkt> packets = Collections.synchronizedList(new ArrayList<>());
    private volatile boolean stop;
    private volatile boolean ready;
    private Thread thread;

    private MiniDump(Set<Integer> ports) { this.ports = ports; }

    public static MiniDump start(Set<Integer> ports) throws InterruptedException {
        MiniDump d = new MiniDump(ports);
        d.thread = Thread.ofPlatform().daemon().start(d);
        while (!d.ready) Thread.sleep(5);
        return d;
    }

    public List<Pkt> stop() throws InterruptedException {
        Thread.sleep(300);
        stop = true;
        thread.join();
        return new ArrayList<>(packets);
    }

    public void run() {
        try (Arena arena = Arena.ofConfined()) {
            int fd = (int) SOCKET.invokeExact(AF_PACKET, SOCK_RAW, ETH_P_ALL_BE);
            if (fd < 0) throw new IllegalStateException("socket 실패 — root 권한이 필요해요");
            MemorySegment tv = arena.allocate(16);
            tv.set(ValueLayout.JAVA_LONG, 8, 100_000);                          // 0.1초마다 깨어나 stop 확인
            int r = (int) SETSOCKOPT.invokeExact(fd, 1, 20, tv, 16);            // SOL_SOCKET, SO_RCVTIMEO
            MemorySegment sll = arena.allocate(20);
            sll.set(ValueLayout.JAVA_SHORT, 0, (short) AF_PACKET);
            sll.set(ValueLayout.JAVA_SHORT, 2, (short) ETH_P_ALL_BE);
            sll.set(I, 4, (int) IFINDEX.invokeExact(arena.allocateFrom("lo")));
            r = (int) BIND.invokeExact(fd, sll, 20);
            MemorySegment buf = arena.allocate(70000), from = arena.allocate(20), fromLen = arena.allocate(4);
            ready = true;
            while (!stop) {
                fromLen.set(I, 0, 20);
                long n = (long) RECVFROM.invokeExact(fd, buf, 70000L, 0, from, fromLen);
                if (n <= 0) continue;
                if ((from.get(ValueLayout.JAVA_BYTE, 10) & 0xff) == PACKET_OUTGOING) continue;
                byte[] p = buf.asSlice(0, n).toArray(ValueLayout.JAVA_BYTE);
                Pkt k = parse(p);
                if (k != null && (ports.contains(k.sport()) || ports.contains(k.dport()))) packets.add(k);
            }
            r = (int) CLOSE.invokeExact(fd);
        } catch (Throwable e) { throw new RuntimeException(e); }
    }

    static Pkt parse(byte[] p) {
        if (p.length < 34 || p[12] != 0x08 || p[13] != 0x00) return null;
        int ihl = (p[14] & 0x0f) * 4, proto = p[23] & 0xff, l4 = 14 + ihl;
        if (proto == 17) {
            byte[] data = Arrays.copyOfRange(p, l4 + 8, p.length);
            return new Pkt(System.nanoTime(), 17, u16(p, l4), u16(p, l4 + 2), 0, 0, 0, 0, ihl, 8, -1, data, p.length);
        }
        if (proto != 6) return null;
        int thl = ((p[l4 + 12] & 0xff) >> 4) * 4;
        int mss = -1;
        for (int i = l4 + 20; i < l4 + thl; ) {
            int kind = p[i] & 0xff;
            if (kind == 0) break;
            if (kind == 1) { i++; continue; }
            if (kind == 2) mss = u16(p, i + 2);
            i += p[i + 1] & 0xff;
        }
        byte[] data = Arrays.copyOfRange(p, l4 + thl, p.length);
        return new Pkt(System.nanoTime(), 6, u16(p, l4), u16(p, l4 + 2), u32(p, l4 + 4), u32(p, l4 + 8), p[l4 + 13] & 0xff, u16(p, l4 + 14), ihl, thl, mss, data, p.length);
    }

    static int u16(byte[] b, int i) { return ((b[i] & 0xff) << 8) | (b[i + 1] & 0xff); }
    static long u32(byte[] b, int i) { return ((long) u16(b, i) << 16) | u16(b, i + 2); }
}

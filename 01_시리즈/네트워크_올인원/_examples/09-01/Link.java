import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 느리고 가끔 패킷을 잃는 회선을 흉내 내요. 두 컴퓨터의 패킷을 받아서 지연, 유실, 속도 제한을 넣고 건네줘요.
 * a와 b는 자기 IP 패킷을 UDP에 담아 9000번으로 보내요. 7777번에 명령을 보내면 회선의 성질이 바뀌어요.
 *   delay 50     한쪽 방향의 지연 50ms (왕복 100ms)
 *   loss 2       패킷 2%를 잃어요
 *   rate 10000   초당 10,000kbit. 0이면 제한 없음
 *   queue 100    속도 제한 앞의 줄에 설 수 있는 패킷 수. 넘치면 버려요
 *   dropdata 1   a가 보내는 데이터가 든 TCP 패킷을 앞으로 1개 버려요
 *   dropsyn 2    a가 보내는 SYN을 앞으로 2개 버려요
 *   dropack 1    b가 보내는 데이터 없는 ACK를 앞으로 1개 버려요
 *   dropacka 1   a가 보내는 데이터 없는 ACK를 앞으로 1개 버려요
 *   cut 1        선을 뽑아요. 0이면 다시 꽂아요
 *   jitter 20    패킷마다 0~20ms를 더 기다리게 해요. 순서가 바뀔 수 있어요 (PART 10)
 *   droptcp 3    a가 보내는 데이터가 든 TCP 패킷 가운데 지금부터 3번째를 버려요 (PART 10)
 *   dropudp 2    a가 보내는 UDP 패킷 가운데 지금부터 2번째를 버려요 (PART 10)
 *   dropudpb 1   b가 보내는 UDP 패킷 가운데 지금부터 1번째를 버려요 (PART 10)
 *   noudp 1      UDP를 모두 버려요. UDP를 막은 방화벽 흉내예요. 0이면 다시 지나가요 (PART 10)
 *   dupudp 2     지금부터 2번째를 두 번 전달해요 (PART 10)
 *   lateudp 2    지금부터 2번째를 60ms 늦게 전달해요 (PART 10)
 *   dropbig 9    b가 보내는 800바이트 넘는 패킷 가운데 지금부터 9번째를 버려요. TCP와 UDP를 똑같이 세요 (PART 12)
 */
public class Link {
    static volatile double delayMs = 0, loss = 0, jitterMs = 0;
    static volatile long rateKbit = 0;
    static volatile int queue = 100;
    static volatile boolean cut = false, noUdp = false;
    static final AtomicInteger dropData = new AtomicInteger(), dropSyn = new AtomicInteger(), dropAck = new AtomicInteger(), dropAckA = new AtomicInteger(),
            dropTcp = new AtomicInteger(), dropUdp = new AtomicInteger(), dropUdpB = new AtomicInteger(), dupUdp = new AtomicInteger(), lateUdp = new AtomicInteger(), dropBig = new AtomicInteger();
    static final AtomicLong lost = new AtomicLong(), overflow = new AtomicLong(), passed = new AtomicLong();

    record Packet(long at, long seq, byte[] data, int length, SocketAddress to) implements Delayed {
        public long getDelay(TimeUnit unit) { return unit.convert(at - System.nanoTime(), TimeUnit.NANOSECONDS); }
        public int compareTo(Delayed o) { var p = (Packet) o; return at != p.at ? Long.compare(at, p.at) : Long.compare(seq, p.seq); }
    }

    public static void main(String[] args) throws Exception {
        var a = new InetSocketAddress(args[0], 9000);
        var b = new InetSocketAddress(args[1], 9000);
        var socket = new DatagramSocket(9000);
        socket.setReceiveBufferSize(8 << 20);
        var line = new DelayQueue<Packet>();
        Thread.ofPlatform().daemon().start(() -> { try { while (true) { var p = line.take(); socket.send(new DatagramPacket(p.data, p.length, p.to)); } } catch (Exception e) { e.printStackTrace(); } });
        Thread.ofPlatform().daemon().start(Link::control);
        long[] free = new long[2];                                   // 방향마다 회선이 비는 시각
        var waiting = List.of(new ArrayDeque<Long>(), new ArrayDeque<Long>());   // 방향마다 줄에 선 패킷이 떠날 시각
        long seq = 0;
        System.out.println("회선 준비 완료");
        while (true) {
            var buf = new byte[2048];
            var in = new DatagramPacket(buf, buf.length);
            socket.receive(in);
            boolean fromA = in.getAddress().equals(a.getAddress());
            boolean udp = fromA && buf[0] >> 4 == 4 && buf[9] == 17, late = udp && nth(lateUdp), twice = udp && nth(dupUdp), gone = udp ? nth(dropUdp) : buf[0] >> 4 == 4 && buf[9] == 17 && nth(dropUdpB);
            if (cut || gone || noUdp && buf[0] >> 4 == 4 && buf[9] == 17 || drop(buf, in.getLength(), fromA)) { lost.incrementAndGet(); continue; }
            long now = System.nanoTime(), leave = now;
            int d = fromA ? 0 : 1;
            if (rateKbit > 0) {
                long perPacket = in.getLength() * 8L * 1_000_000 / rateKbit;                    // 이 패킷을 내보내는 데 걸리는 나노초
                var row = waiting.get(d);
                while (!row.isEmpty() && row.peekFirst() <= now) row.pollFirst();                // 이미 떠난 것은 빼요
                if (row.size() > queue) { overflow.incrementAndGet(); continue; }                // 줄이 꽉 찼어요(하나는 보내는 중)
                leave = free[d] = Math.max(now, free[d]) + perPacket; row.addLast(leave);
            }
            passed.incrementAndGet();
            double wait = delayMs + (jitterMs > 0 ? ThreadLocalRandom.current().nextDouble(jitterMs) : 0) + (late ? 60 : 0);
            for (int i = 0; i < (twice ? 2 : 1); i++) line.add(new Packet(leave + (long) (wait * 1e6), seq++, buf, in.getLength(), fromA ? b : a));
        }
    }

    static boolean drop(byte[] p, int length, boolean fromA) {
        if (loss > 0 && ThreadLocalRandom.current().nextDouble(100) < loss) return true;
        if (!fromA && length > 800 && nth(dropBig)) return true;
        if (length < 40 || p[0] >> 4 != 4 || p[9] != 6) return false;                          // IPv4의 TCP만 골라요
        int ip = (p[0] & 15) * 4, tcp = (p[ip + 12] >> 4 & 15) * 4, flags = p[ip + 13];
        int data = ((p[2] & 255) << 8 | p[3] & 255) - ip - tcp;
        if (fromA && (flags & 2) != 0) return take(dropSyn);
        if (fromA && data > 0) return nth(dropTcp) || take(dropData);
        return data == 0 && (flags & 7) == 0 && take(fromA ? dropAckA : dropAck);
    }

    static boolean take(AtomicInteger n) { return n.getAndUpdate(v -> Math.max(0, v - 1)) > 0; }

    /** 지금부터 n번째일 때 한 번만 참이에요 */
    static boolean nth(AtomicInteger n) { return n.get() > 0 && n.decrementAndGet() == 0; }

    static void control() {
        try (var server = new ServerSocket(7777)) {
            while (true) try (var s = server.accept(); var in = new BufferedReader(new InputStreamReader(s.getInputStream())); var out = new PrintStream(s.getOutputStream(), true)) {
                for (String line; (line = in.readLine()) != null; ) {
                    var w = (line.trim() + " 0").split("\\s+");
                    double v = Double.parseDouble(w[1]);
                    switch (w[0]) {
                        case "delay" -> delayMs = v;
                        case "loss" -> loss = v;
                        case "rate" -> rateKbit = (long) v;
                        case "queue" -> queue = (int) v;
                        case "dropdata" -> dropData.set((int) v);
                        case "dropsyn" -> dropSyn.set((int) v);
                        case "dropack" -> dropAck.set((int) v);
                        case "dropacka" -> dropAckA.set((int) v);
                        case "cut" -> cut = v != 0;
                        case "noudp" -> noUdp = v != 0;
                        case "jitter" -> jitterMs = v;
                        case "droptcp" -> dropTcp.set((int) v);
                        case "dropudp" -> dropUdp.set((int) v);
                        case "dropudpb" -> dropUdpB.set((int) v);
                        case "dupudp" -> dupUdp.set((int) v);
                        case "lateudp" -> lateUdp.set((int) v);
                        case "dropbig" -> dropBig.set((int) v);
                        case "reset" -> { delayMs = loss = jitterMs = 0; dropTcp.set(0); dropUdp.set(0); dropUdpB.set(0); dupUdp.set(0); lateUdp.set(0); dropBig.set(0); rateKbit = 0; queue = 100; cut = noUdp = false; dropData.set(0); dropSyn.set(0); dropAck.set(0); dropAckA.set(0); lost.set(0); overflow.set(0); passed.set(0); }
                        default -> { }
                    }
                }
                out.printf("지연 %.1fms(한쪽), 유실 %.1f%%, 속도 %s, 줄 %d개, 선 %s | 지나감 %d, 잃음 %d, 줄 넘침 %d%n",
                        delayMs, loss, rateKbit == 0 ? "제한 없음" : rateKbit + "kbit/s", queue, cut ? "뽑힘" : "꽂힘", passed.get(), lost.get(), overflow.get());
            } catch (Exception e) { System.out.println("명령 오류: " + e); }
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}

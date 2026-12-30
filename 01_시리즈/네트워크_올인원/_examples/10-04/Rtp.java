import java.io.IOException;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;

/**
 * 20ms짜리 소리를 RTP로 보내고, 받는 쪽에서 얼마나 기다렸다 틀지를 비교해요.
 *   java Rtp.java send <주소> <포트> <개수>      172바이트(RTP 헤더 12 + 소리 160)를 20ms마다 보내요
 *   java Rtp.java recv <포트>                  흔들림(jitter)을 재고, 버퍼 크기마다 늦어서 못 튼 개수를 세요
 * 소리는 G.711(전화 품질, 초당 8,000개 × 1바이트)이라고 치고 0으로 채워요.
 */
public class Rtp {
    static final int FRAME_MS = 20, SAMPLES = 160;                      // 8,000 × 0.02초 = 160
    record Arrival(int seq, long timestamp, double ms) { }

    public static void main(String[] a) throws Exception {
        if (a[0].equals("send")) send(new InetSocketAddress(a[1], Integer.parseInt(a[2])), Integer.parseInt(a[3]));
        else receive(Integer.parseInt(a[1]));
    }

    static void send(InetSocketAddress to, int count) throws Exception {
        var random = new Random();
        int seq = random.nextInt(1 << 16), ssrc = random.nextInt();     // 첫 번호와 보내는 이 번호는 무작위로 정해요
        long timestamp = Integer.toUnsignedLong(random.nextInt());
        try (var socket = new DatagramSocket()) {
            long next = System.nanoTime();
            for (int i = 0; i < count; i++) {
                var p = ByteBuffer.allocate(12 + SAMPLES);
                p.put((byte) 0x80).put((byte) (i == 0 ? 0x80 : 0));     // 버전 2, 종류 0(PCMU). 첫 패킷에는 M 표시
                p.putShort((short) (seq + i)).putInt((int) (timestamp + (long) i * SAMPLES)).putInt(ssrc);
                socket.send(new DatagramPacket(p.array(), p.capacity(), to));
                next += FRAME_MS * 1_000_000L;
                Thread.sleep(Math.max(0, (next - System.nanoTime()) / 1_000_000));
            }
        }
    }

    static void receive(int port) throws IOException {
        var got = new ArrayList<Arrival>();
        try (var socket = new DatagramSocket(port)) {
            socket.setSoTimeout(15_000);
            while (true) {
                var p = new DatagramPacket(new byte[1500], 1500);
                try { socket.receive(p); } catch (SocketTimeoutException e) { break; }
                socket.setSoTimeout(1000);
                var b = ByteBuffer.wrap(p.getData());
                got.add(new Arrival(b.getShort(2) & 0xffff, Integer.toUnsignedLong(b.getInt(4)), System.nanoTime() / 1e6));
            }
        }
        if (got.isEmpty()) return;
        double jitter = 0;                                              // RFC 3550 6.4.1의 식
        int swapped = 0;
        for (int i = 1; i < got.size(); i++) {
            var p = got.get(i - 1); var q = got.get(i);
            double d = (q.ms - p.ms) - (q.timestamp - p.timestamp) / 8.0;   // 도착 간격 - 보낸 간격
            jitter += (Math.abs(d) - jitter) / 16;
            if (q.seq < p.seq) swapped++;
        }
        var first = got.getFirst();
        int sent = got.stream().mapToInt(Arrival::seq).max().getAsInt() - first.seq + 1;
        System.out.printf("보낸 것 %d개, 받은 것 %d개, 순서 바뀜 %d번, 흔들림 %.1fms%n", sent, got.size(), swapped, jitter);
        double least = got.stream().mapToDouble(q -> q.ms - (q.seq - first.seq) * FRAME_MS).min().getAsDouble();
        for (int i = 0; i < Math.min(8, got.size()); i++) {                 // 0ms = 1번이 가장 빨리 왔다면 도착했을 때
            var q = got.get(i); int n = q.seq - first.seq;
            System.out.printf("  %d번 소리: %5.1fms에 도착, 제때보다 %4.1fms 늦음%n", n + 1, q.ms - least, q.ms - least - n * FRAME_MS);
        }
        for (int buffer : new int[]{0, 20, 40, 60}) {
            long late = got.stream().filter(q -> q.ms - (q.seq - first.seq) * FRAME_MS > least + buffer + 0.5).count();
            System.out.printf("버퍼 %2dms: 늦어서 못 튼 것 %3d개, 사라진 것 %d개, 빈 소리 %.0f%%%n", buffer, late, sent - got.size(), 100.0 * (late + sent - got.size()) / sent);
        }
    }
}

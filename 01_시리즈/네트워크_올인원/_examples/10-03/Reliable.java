import java.io.IOException;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;

/**
 * UDP 위에 만든 작은 신뢰성이에요. 번호, 확인(ACK), 재전송, 중복 제거, 순서 맞추기만 있어요.
 *   java Reliable.java recv <포트> raw|reliable                     raw는 온 그대로, reliable은 정리해서 전달해요
 *   java Reliable.java send <주소> <포트> raw|reliable <개수> <창> [간격 ms]   창 = 확인을 기다리지 않고 보내는 최대 개수
 * 재전송 시간은 120ms예요. java -DRTO=30 Reliable.java …처럼 바꿔 볼 수 있어요
 * 배우려고 만든 코드예요. 혼잡 제어, 암호화, 상대 확인이 없으니 실제 서비스에 쓰지 마세요.
 */
public class Reliable {
    static final int DATA = 0, ACK = 1, RTO_MS = Integer.getInteger("RTO", 120), MAX_TRIES = 5;

    public static void main(String[] a) throws Exception {
        if (a[0].equals("recv")) receive(Integer.parseInt(a[1]), a[2].equals("reliable"));
        else send(new InetSocketAddress(a[1], Integer.parseInt(a[2])), a[3].equals("reliable"), Integer.parseInt(a[4]), Integer.parseInt(a[5]), a.length > 6 ? Integer.parseInt(a[6]) : 0);
    }

    static DatagramPacket packet(int type, int seq, SocketAddress to) { return new DatagramPacket(ByteBuffer.allocate(8).putInt(type).putInt(seq).array(), 8, to); }

    static void log(long from, String text) { System.out.printf("%4dms  %s%n", (System.nanoTime() - from) / 1_000_000, text); }

    // ---- 받는 쪽 ----
    static void receive(int port, boolean reliable) throws IOException {
        try (var socket = new DatagramSocket(port)) {
            var waiting = new TreeSet<Integer>();                      // 먼저 와서 앞 번호를 기다리는 것
            warmUp();
            int next = 1;                                              // 다음에 건네줄 번호
            long start = 0;
            socket.setSoTimeout(15_000);
            while (true) {
                var p = new DatagramPacket(new byte[8], 8);
                try { socket.receive(p); } catch (SocketTimeoutException e) { return; }
                socket.setSoTimeout(1500);
                if (start == 0) start = System.nanoTime();
                int seq = ByteBuffer.wrap(p.getData()).getInt(4);
                if (!reliable) { log(start, seq + "번 받음"); continue; }
                socket.send(packet(ACK, seq, p.getSocketAddress()));   // 중복이어도 다시 확인해 줘요. 앞의 ACK가 사라졌을 수 있어요
                if (seq < next || !waiting.add(seq)) { log(start, seq + "번 중복, 버림. ACK만 다시"); continue; }
                if (seq > next) log(start, seq + "번 도착, " + next + "번을 기다림");
                while (waiting.remove(next)) log(start, "    " + next++ + "번 전달");
            }
        }
    }

    // ---- 보내는 쪽 ----
    static void send(InetSocketAddress to, boolean reliable, int count, int window, int gapMs) throws Exception {
        try (var socket = new DatagramSocket()) {
            socket.connect(to);
            if (!reliable) { for (int i = 1; i <= count; i++) socket.send(packet(DATA, i, to)); return; }
            var sentAt = new TreeMap<Integer, Long>();                 // 확인을 기다리는 번호와 마지막으로 보낸 시각
            var tries = new HashMap<Integer, Integer>();
            int nextSeq = 1;
            boolean detail = count <= 5;                                // 적게 보낼 때만 하나씩 적어요
            warmUp();
            long start = System.nanoTime();
            while (nextSeq <= count || !sentAt.isEmpty()) {
                while (nextSeq <= count && sentAt.size() < window) { if (detail) log(start, nextSeq + "번 보냄"); transmit(socket, to, nextSeq++, sentAt, tries); Thread.sleep(gapMs); }
                long oldest = Collections.min(sentAt.values());
                long wait = RTO_MS - (System.nanoTime() - oldest) / 1_000_000;
                socket.setSoTimeout((int) Math.max(1, wait));
                try {
                    var p = new DatagramPacket(new byte[8], 8);
                    socket.receive(p);
                    int seq = ByteBuffer.wrap(p.getData()).getInt(4);
                    sentAt.remove(seq);
                    if (detail) log(start, "        " + seq + "번 ACK");
                } catch (SocketTimeoutException e) {
                    long now = System.nanoTime();
                    for (int seq : List.copyOf(sentAt.keySet())) {
                        if (now - sentAt.get(seq) < RTO_MS * 1_000_000L) continue;
                        if (tries.get(seq) >= MAX_TRIES) throw new IOException(seq + "번을 " + MAX_TRIES + "번 보내도 답이 없어요");
                        log(start, seq + "번의 ACK가 " + RTO_MS + "ms 동안 없음, 다시 보냄");
                        transmit(socket, to, seq, sentAt, tries);
                    }
                }
            }
            log(start, count + "개 모두 확인받음 (창 " + window + "). 데이터를 보낸 횟수 " + tries.values().stream().mapToInt(i -> i).sum() + "번");
        }
    }

    /** 자바는 처음 부르는 코드가 느려서, 재기 전에 혼자 몇 번 주고받아요. */
    static void warmUp() throws IOException {
        try (var self = new DatagramSocket(0, InetAddress.getLoopbackAddress())) {
            for (int i = 0; i < 300; i++) { self.send(packet(DATA, i, self.getLocalSocketAddress())); self.receive(new DatagramPacket(new byte[8], 8)); }
            log(System.nanoTime(), "준비 끝");
        }
    }

    static void transmit(DatagramSocket socket, InetSocketAddress to, int seq, Map<Integer, Long> sentAt, Map<Integer, Integer> tries) throws IOException {
        socket.send(packet(DATA, seq, to));
        sentAt.put(seq, System.nanoTime());
        tries.merge(seq, 1, Integer::sum);
    }
}

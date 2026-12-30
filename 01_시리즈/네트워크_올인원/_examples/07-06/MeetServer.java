import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 07-06: 인터넷 쪽에서 두 사람을 만나게 해 주는 서버예요. 역할 세 가지를 한 프로그램에 모았어요.
 *   UDP 3478  STUN      "당신은 바깥에서 이 주소로 보여요" (RFC 8489의 Binding 요청과 응답)
 *   TCP 7100  시그널링   두 사람의 주소를 서로에게 전해요. 표준이 없어서 서비스마다 직접 만드는 부분이에요
 *   UDP 3479  중계       TURN의 역할만 흉내 내요. 진짜 TURN(RFC 8656)과는 메시지 형식이 달라요
 */
public class MeetServer {
    static final int MAGIC_COOKIE = 0x2112A442;

    public static void main(String[] args) throws Exception {
        Thread.ofPlatform().start(() -> run(MeetServer::stun));
        Thread.ofPlatform().start(() -> run(MeetServer::relay));
        signaling();
    }

    /** 요청의 출발지 주소를 XOR-MAPPED-ADDRESS에 담아 돌려줘요. */
    static void stun() throws IOException {
        try (var socket = new DatagramSocket(3478)) {
            var in = new DatagramPacket(new byte[1500], 1500);
            while (true) {
                in.setLength(1500);
                socket.receive(in);
                ByteBuffer request = ByteBuffer.wrap(in.getData(), 0, in.getLength());
                if (in.getLength() < 20 || request.getShort(0) != 0x0001 || request.getInt(4) != MAGIC_COOKIE) continue;
                byte[] transactionId = new byte[12];
                request.get(8, transactionId);

                ByteBuffer reply = ByteBuffer.allocate(32);
                reply.putShort((short) 0x0101);                                  // Binding 성공 응답
                reply.putShort((short) 12);                                      // 속성의 길이
                reply.putInt(MAGIC_COOKIE).put(transactionId);
                reply.putShort((short) 0x0020).putShort((short) 8);              // XOR-MAPPED-ADDRESS, 8바이트
                reply.put((byte) 0).put((byte) 1);                               // 1 = IPv4
                reply.putShort((short) (in.getPort() ^ (MAGIC_COOKIE >>> 16)));
                reply.putInt(ByteBuffer.wrap(in.getAddress().getAddress()).getInt() ^ MAGIC_COOKIE);
                socket.send(new DatagramPacket(reply.array(), 32, in.getSocketAddress()));
            }
        }
    }

    /** 한 줄씩 받은 두 사람의 정보를 맞바꿔 줘요. */
    static void signaling() throws IOException {
        try (var server = new ServerSocket(7100)) {
            while (true) {
                try (Socket a = server.accept(); Socket b = server.accept()) {
                    String fromA = reader(a).readLine(), fromB = reader(b).readLine();
                    a.getOutputStream().write((fromB + "\n").getBytes(StandardCharsets.UTF_8));
                    b.getOutputStream().write((fromA + "\n").getBytes(StandardCharsets.UTF_8));
                }
            }
        }
    }

    /** 가장 최근에 인사한 두 주소 사이에서 패킷을 옮겨요. */
    static void relay() throws IOException {
        var members = new LinkedHashSet<SocketAddress>();
        try (var socket = new DatagramSocket(3479)) {
            var in = new DatagramPacket(new byte[1500], 1500);
            while (true) {
                in.setLength(1500);
                socket.receive(in);
                members.add(in.getSocketAddress());
                while (members.size() > 2) members.removeFirst();
                for (SocketAddress other : members)
                    if (!other.equals(in.getSocketAddress())) socket.send(new DatagramPacket(in.getData(), in.getLength(), other));
            }
        }
    }

    static BufferedReader reader(Socket s) throws IOException {
        return new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
    }

    interface Task { void go() throws Exception; }
    static void run(Task task) {
        try { task.go(); } catch (Exception e) { e.printStackTrace(); System.exit(1); }
    }
}

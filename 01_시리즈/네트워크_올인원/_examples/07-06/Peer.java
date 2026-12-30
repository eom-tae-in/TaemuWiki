import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/**
 * 07-06: NAT 뒤에 있는 두 사람이 서로 직접 통신해 봐요. 양쪽에서 거의 같은 때에 실행하세요.
 * 사용: java Peer.java <이름> [만남 서버] [두 번째 STUN 서버]
 */
public class Peer {
    static final int MAGIC_COOKIE = 0x2112A442;

    public static void main(String[] args) throws Exception {
        String name = args[0];
        String meet = args.length > 1 ? args[1] : "172.28.53.80";
        String second = args.length > 2 ? args[2] : "172.28.53.81";

        try (var socket = new DatagramSocket()) {                 // 처음부터 끝까지 이 소켓 하나만 써요
            socket.setSoTimeout(300);

            // 1. 바깥에서 보이는 내 주소를 두 서버에 물어요
            InetSocketAddress outside = askStun(socket, new InetSocketAddress(meet, 3478));
            InetSocketAddress outside2 = askStun(socket, new InetSocketAddress(second, 3478));
            System.out.printf("[%s] 내 포트 %d%n", name, socket.getLocalPort());
            System.out.printf("[%s] %s에게는 %s, %s에게는 %s%n", name, meet, text(outside), second, text(outside2));
            System.out.printf("[%s] %s%n", name, outside.equals(outside2)
                    ? "상대가 달라도 같은 주소예요 -> 구멍 뚫기를 해 볼 만해요"
                    : "상대마다 주소가 달라요 -> 알려 준 주소가 쓸모없어져요");

            // 2. 시그널링 서버로 주소를 맞바꿔요
            InetSocketAddress other;
            try (var signal = new Socket(meet, 7100)) {
                signal.getOutputStream().write((text(outside) + "\n").getBytes(StandardCharsets.UTF_8));
                String line = new BufferedReader(new InputStreamReader(signal.getInputStream(), StandardCharsets.UTF_8)).readLine();
                other = parse(line);
            }
            System.out.printf("[%s] 상대의 주소 %s%n", name, text(other));

            // 3. 서로에게 동시에 보내요. 내가 보낸 패킷이 내 NAT에 상대를 위한 구멍을 만들어요
            if (exchange(socket, other, name)) { System.out.printf("[%s] 직접 통신 성공%n", name); return; }

            // 4. 안 되면 중계 서버를 거쳐요
            System.out.printf("[%s] 직접 통신 실패 -> 중계로 바꿔요%n", name);
            boolean relayed = exchange(socket, new InetSocketAddress(meet, 3479), name);
            System.out.printf("[%s] 중계 %s%n", name, relayed ? "성공" : "실패");
        }
    }

    /** 3초 동안 인사를 보내고, 상대가 내 인사를 받았다는 답("ack")까지 확인해요. */
    static boolean exchange(DatagramSocket socket, InetSocketAddress to, String name) throws IOException {
        boolean heardAck = false;
        long end = System.nanoTime() + 3_000_000_000L;
        while (System.nanoTime() < end) {
            send(socket, to, "hello from " + name);
            try {
                var in = new DatagramPacket(new byte[1500], 1500);
                socket.receive(in);
                String message = new String(in.getData(), 0, in.getLength(), StandardCharsets.UTF_8);
                if (message.startsWith("hello")) {
                    send(socket, (InetSocketAddress) in.getSocketAddress(), "ack " + message);
                } else if (message.startsWith("ack") && !heardAck) {
                    heardAck = true;
                    System.out.printf("[%s] 받음 \"%s\" (%s에서)%n", name, message, text((InetSocketAddress) in.getSocketAddress()));
                    end = Math.min(end, System.nanoTime() + 1_000_000_000L);      // 상대의 인사에도 답할 시간을 남겨요
                }
            } catch (SocketTimeoutException retry) { /* 다시 보내요 */ }
        }
        return heardAck;
    }

    static InetSocketAddress askStun(DatagramSocket socket, InetSocketAddress server) throws IOException {
        byte[] transactionId = new byte[12];
        new SecureRandom().nextBytes(transactionId);
        ByteBuffer request = ByteBuffer.allocate(20);
        request.putShort((short) 0x0001).putShort((short) 0).putInt(MAGIC_COOKIE).put(transactionId);   // Binding 요청
        for (int attempt = 0; attempt < 5; attempt++) {
            socket.send(new DatagramPacket(request.array(), 20, server));
            try {
                var in = new DatagramPacket(new byte[1500], 1500);
                socket.receive(in);
                ByteBuffer reply = ByteBuffer.wrap(in.getData());
                int port = (reply.getShort(26) ^ (MAGIC_COOKIE >>> 16)) & 0xffff;
                byte[] address = ByteBuffer.allocate(4).putInt(reply.getInt(28) ^ MAGIC_COOKIE).array();
                return new InetSocketAddress(InetAddress.getByAddress(address), port);
            } catch (SocketTimeoutException retry) { /* UDP는 사라질 수 있으니 다시 물어요 */ }
        }
        throw new IOException("STUN 서버가 답하지 않아요: " + server);
    }

    static void send(DatagramSocket socket, InetSocketAddress to, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        socket.send(new DatagramPacket(bytes, bytes.length, to));
    }
    static String text(InetSocketAddress a) { return a.getAddress().getHostAddress() + ":" + a.getPort(); }
    static InetSocketAddress parse(String s) { return new InetSocketAddress(s.split(":")[0], Integer.parseInt(s.split(":")[1])); }
}

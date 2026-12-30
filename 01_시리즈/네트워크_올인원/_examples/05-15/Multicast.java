import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.StandardProtocolFamily;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.nio.channels.MembershipKey;
import java.nio.charset.StandardCharsets;

/** 멀티캐스트 그룹에 가입해 한 번 받거나(recv), 그룹에 한 번 보내요(send). */
public class Multicast {
    static final InetAddress GROUP = InetAddress.ofLiteral("239.1.2.3");     // 조직 안에서 쓰는 범위
    static final int PORT = 5007;

    public static void main(String[] args) throws Exception {
        NetworkInterface nic = NetworkInterface.getByName(args.length > 1 ? args[1] : "eth0");
        if (args.length > 0 && args[0].equals("recv")) receive(nic); else send(nic);
    }

    static void receive(NetworkInterface nic) throws Exception {
        try (DatagramChannel channel = DatagramChannel.open(StandardProtocolFamily.INET)
                .setOption(StandardSocketOptions.SO_REUSEADDR, true)         // 한 컴퓨터에서 여러 프로그램이 함께 받아요
                .bind(new InetSocketAddress(PORT))) {
            MembershipKey key = channel.join(GROUP, nic);                    // 커널이 IGMP 가입 알림을 보내요
            ByteBuffer buffer = ByteBuffer.allocate(1500);
            var from = channel.receive(buffer);
            System.out.println(from + " -> " + StandardCharsets.UTF_8.decode(buffer.flip()));
            key.drop();                                                      // 탈퇴해요
        }
    }

    static void send(NetworkInterface nic) throws Exception {
        try (DatagramChannel channel = DatagramChannel.open(StandardProtocolFamily.INET)
                .setOption(StandardSocketOptions.IP_MULTICAST_IF, nic)       // 어느 랜카드로 내보낼지
                .setOption(StandardSocketOptions.IP_MULTICAST_TTL, 1)) {     // 1이면 라우터를 넘지 않아요
            channel.send(ByteBuffer.wrap("자전거 123번 대여됨".getBytes(StandardCharsets.UTF_8)), new InetSocketAddress(GROUP, PORT));
        }
    }
}

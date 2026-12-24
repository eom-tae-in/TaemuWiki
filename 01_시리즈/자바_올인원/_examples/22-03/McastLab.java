import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.util.ArrayList;
import java.util.List;

/** 22-03 ⑧⑨ 멀티캐스트와 브로드캐스트. 루프백(lo) + TTL 0이라 패킷이 이 컴퓨터 밖으로 나가지 않아요. java McastLab.java */
public class McastLab {
    static final int PORT = 6789;
    static final InetSocketAddress GROUP = new InetSocketAddress("239.1.2.3", PORT);

    public static void main(String[] args) throws Exception {
        NetworkInterface lo = NetworkInterface.getByInetAddress(InetAddress.getLoopbackAddress());
        System.out.println("⑧ 멀티캐스트 — 같은 포트에 소켓 3개, A와 B만 239.1.2.3 그룹에 가입");
        try (var a = open(); var b = open(); var c = open(); var sender = new DatagramSocket(new InetSocketAddress("127.0.0.1", 0))) {
            a.joinGroup(GROUP, lo);
            b.joinGroup(GROUP, lo);
            sender.setOption(StandardSocketOptions.IP_MULTICAST_IF, lo);
            System.out.println("  보내는 소켓의 기본 TTL " + sender.getOption(StandardSocketOptions.IP_MULTICAST_TTL) + "(같은 네트워크까지만) → 0(이 컴퓨터 안에서만)으로 바꿈");
            sender.setOption(StandardSocketOptions.IP_MULTICAST_TTL, 0);
            send(sender, "가격 1200", GROUP);
            System.out.println("  그룹으로 한 번 보냄         → A " + got(a) + " | B " + got(b) + " | C(가입 안 함) " + got(c));
            b.leaveGroup(GROUP, lo);
            send(sender, "가격 1300", GROUP);
            System.out.println("  B가 leaveGroup한 뒤         → A " + got(a) + " | B " + got(b));
            send(sender, "귓속말", new InetSocketAddress("127.0.0.1", PORT));
            System.out.println("  127.0.0.1로 그냥 보냄       → A " + got(a) + " | B " + got(b) + " | C " + got(c) + " ← 포트를 함께 써도 유니캐스트는 한 소켓만");
        }

        System.out.println("\n⑨ 브로드캐스트 허락 — 255.255.255.255로 보내기(허락이 없으면 커널이 막는지만 확인)");
        try (var s = new DatagramSocket(); DatagramChannel ch = DatagramChannel.open()) {
            System.out.println("  SO_BROADCAST 기본값: DatagramSocket " + s.getBroadcast() + ", DatagramChannel " + ch.getOption(StandardSocketOptions.SO_BROADCAST));
            try { ch.send(ByteBuffer.wrap(new byte[1]), new InetSocketAddress("255.255.255.255", PORT)); System.out.println("  DatagramChannel → 보내짐"); }
            catch (SocketException e) { System.out.println("  DatagramChannel → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        }
    }

    static DatagramSocket open() throws Exception {
        DatagramSocket s = new DatagramSocket((SocketAddress) null);      // 아직 묶지 않음
        s.setReuseAddress(true);                                          // 같은 포트를 여러 소켓이 함께 받도록
        s.bind(new InetSocketAddress(PORT));
        s.setSoTimeout(200);
        return s;
    }
    static void send(DatagramSocket s, String text, SocketAddress to) throws Exception { byte[] b = text.getBytes("UTF-8"); s.send(new DatagramPacket(b, b.length, to)); }
    static List<String> got(DatagramSocket s) throws Exception {
        List<String> l = new ArrayList<>();
        while (true) {
            DatagramPacket p = new DatagramPacket(new byte[100], 100);
            try { s.receive(p); l.add(new String(p.getData(), 0, p.getLength(), "UTF-8")); } catch (SocketTimeoutException e) { return l; }
        }
    }
}

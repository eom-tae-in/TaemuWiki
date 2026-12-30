import java.net.*;
import java.nio.channels.*;
import java.util.*;

/** 두 소켓이 같은 포트를 쓸 수 있는 조건을 하나씩 시험해요. */
public class BindRules {
    static final int PORT = 18080;

    public static void main(String[] args) throws Exception {
        System.out.println("먼저 듣는 소켓        나중에 bind           선택지          결과");
        listen("127.0.0.1", "127.0.0.1", null);
        listen("127.0.0.1", "127.0.0.2", null);
        listen("0.0.0.0", "127.0.0.1", null);
        listen("0.0.0.0", "127.0.0.1", StandardSocketOptions.SO_REUSEADDR);
        listen("127.0.0.1", "127.0.0.1", StandardSocketOptions.SO_REUSEPORT);
        try (var tcp = ServerSocketChannel.open().bind(new InetSocketAddress(PORT)); var udp = DatagramChannel.open().bind(new InetSocketAddress(PORT))) {
            System.out.println("TCP " + tcp.getLocalAddress() + " 와 UDP " + udp.getLocalAddress() + "는 함께 쓸 수 있어요");
        }
        timeWait(false);
        timeWait(true);
        try (var s = ServerSocketChannel.open()) { System.out.println("이 환경의 Java ServerSocket 기본 SO_REUSEADDR: " + s.getOption(StandardSocketOptions.SO_REUSEADDR)); }
        spread();
    }

    static void listen(String first, String second, SocketOption<Boolean> option) throws Exception {
        try (var a = channel(option); var b = channel(option)) {
            a.bind(new InetSocketAddress(first, PORT));
            String result = "성공";
            try { b.bind(new InetSocketAddress(second, PORT)); } catch (BindException e) { result = e.getMessage(); }
            System.out.printf("%-20s %-20s %-14s %s%n", first, second, option == null ? "없음" : option.name(), result);
        }
    }

    static ServerSocketChannel channel(SocketOption<Boolean> option) throws Exception {
        var c = ServerSocketChannel.open().setOption(StandardSocketOptions.SO_REUSEADDR, option == StandardSocketOptions.SO_REUSEADDR);
        return option == null ? c : c.setOption(option, true);
    }

    /** 서버가 먼저 연결을 닫아 TIME_WAIT를 남긴 뒤 바로 다시 켜요. */
    static void timeWait(boolean reuse) throws Exception {
        int port = PORT + (reuse ? 2 : 1);
        try (var s = ServerSocketChannel.open().setOption(StandardSocketOptions.SO_REUSEADDR, reuse).bind(new InetSocketAddress("127.0.0.1", port));
             var client = SocketChannel.open(s.getLocalAddress())) {
            s.accept().close();                                     // 서버가 먼저 닫아요
            client.read(java.nio.ByteBuffer.allocate(1));           // FIN을 받고
        }                                                           // 클라이언트도 닫아요. 서버 쪽에 TIME_WAIT가 남아요
        Thread.sleep(100);
        String result = "성공";
        try (var again = ServerSocketChannel.open().setOption(StandardSocketOptions.SO_REUSEADDR, reuse)) {
            again.bind(new InetSocketAddress("127.0.0.1", port));
        } catch (BindException e) { result = e.getMessage(); }
        System.out.printf("TIME_WAIT가 남은 포트에 다시 켜기, SO_REUSEADDR=%s: %s%n", reuse, result);
    }

    /** SO_REUSEPORT로 소켓 4개가 같은 포트를 듣고, 연결 4,000개가 어떻게 나뉘는지 봐요. */
    static void spread() throws Exception {
        var listeners = new ArrayList<ServerSocketChannel>();
        for (int i = 0; i < 4; i++) {
            var s = channel(StandardSocketOptions.SO_REUSEPORT).bind(new InetSocketAddress("127.0.0.1", PORT), 4096);
            s.configureBlocking(false);
            listeners.add(s);
        }
        int[] count = new int[4];
        for (int i = 0; i < 4_000; i++) {
            try (var c = SocketChannel.open(new InetSocketAddress("127.0.0.1", PORT))) {
                for (boolean found = false; !found; )
                    for (int k = 0; k < 4 && !found; k++)
                        try (var got = listeners.get(k).accept()) { if (got != null) { count[k]++; found = true; } }
            }
        }
        System.out.println("SO_REUSEPORT 소켓 4개가 나눠 받은 연결 수: " + Arrays.toString(count));
        for (var s : listeners) s.close();
    }
}

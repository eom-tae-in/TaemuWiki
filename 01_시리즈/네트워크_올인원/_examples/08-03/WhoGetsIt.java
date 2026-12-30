import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.util.*;

/** 같은 포트를 여러 소켓이 쓸 때 커널이 누구에게 주는지 확인해요. */
public class WhoGetsIt {
    static final int PORT = 5000;

    public static void main(String[] args) throws Exception {
        udp();
        tcp();
    }

    static void udp() throws Exception {
        try (var any = open("0.0.0.0"); var one = open("127.0.0.2"); var pair = open("127.0.0.2");
             var friend = DatagramChannel.open().bind(new InetSocketAddress("127.0.0.1", 6000));
             var stranger = DatagramChannel.open().bind(new InetSocketAddress("127.0.0.1", 6001))) {
            pair.connect(new InetSocketAddress("127.0.0.1", 6000));                    // 6000번 상대하고만 이야기하는 소켓
            var names = new LinkedHashMap<String, DatagramChannel>();
            names.put("모든 주소:5000", any);
            names.put("127.0.0.2:5000", one);
            names.put("127.0.0.2:5000 <-> 127.0.0.1:6000 전용", pair);
            for (var c : names.values()) c.configureBlocking(false);
            send(friend, "127.0.0.2", names);
            send(stranger, "127.0.0.2", names);
            send(stranger, "127.0.0.3", names);
        }
    }

    static DatagramChannel open(String ip) throws Exception {
        return DatagramChannel.open().setOption(StandardSocketOptions.SO_REUSEADDR, true).bind(new InetSocketAddress(ip, PORT));
    }

    static void send(DatagramChannel from, String to, Map<String, DatagramChannel> names) throws Exception {
        from.send(ByteBuffer.wrap(new byte[]{1}), new InetSocketAddress(to, PORT));
        Thread.sleep(50);
        for (var e : names.entrySet())
            if (e.getValue().receive(ByteBuffer.allocate(8)) != null)
                System.out.printf("UDP %s -> %s:%d   받은 소켓: %s%n", from.getLocalAddress(), to, PORT, e.getKey());
    }

    static void tcp() throws Exception {
        try (var listener = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", PORT));
             var a = SocketChannel.open(listener.getLocalAddress()); var sa = listener.accept();
             var b = SocketChannel.open(listener.getLocalAddress()); var sb = listener.accept()) {
            b.write(ByteBuffer.wrap("B".getBytes()));
            a.write(ByteBuffer.wrap("A".getBytes()));
            for (var s : List.of(sa, sb)) {
                var buf = ByteBuffer.allocate(8);
                s.read(buf);
                System.out.printf("TCP %s -> %s   받은 글자: %s%n", s.getRemoteAddress(), s.getLocalAddress(), new String(buf.array(), 0, buf.position()));
            }
        }
    }
}

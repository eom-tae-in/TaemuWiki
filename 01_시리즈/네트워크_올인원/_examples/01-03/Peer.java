import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** 같은 프로그램이 서버도 되고 클라이언트도 되는 피어예요. JDK 25에서 실행했어요. */
public class Peer {
    final String name;
    final ServerSocket door;

    Peer(String name) throws IOException {
        this.name = name;
        this.door = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());   // 0: 빈 포트를 골라 줘요
        Thread.ofVirtual().start(this::serve);
    }

    void serve() {                                            // 서버 역할
        while (true) {
            try (Socket s = door.accept()) {
                s.getOutputStream().write((name + "가 가진 조각").getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    void fetchFrom(Peer other) throws IOException {           // 클라이언트 역할
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), other.door.getLocalPort()), 1000);
            String piece = new String(s.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            System.out.println(name + "가 받음: " + piece);
        }
    }

    public static void main(String[] args) throws IOException {
        Peer a = new Peer("A"), b = new Peer("B"), c = new Peer("C");
        a.fetchFrom(b);
        b.fetchFrom(c);
        c.fetchFrom(a);
    }
}

import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;

/** 12-10 퀴즈 2 확인: 논블로킹 read의 세 가지 반환값 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        try (ServerSocketChannel server = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
             SocketChannel c = SocketChannel.open(server.getLocalAddress())) {
            SocketChannel peer = server.accept();
            c.configureBlocking(false);
            ByteBuffer b = ByteBuffer.allocate(64);
            int none = c.read(b);
            peer.write(ByteBuffer.wrap("hello".getBytes()));
            Thread.sleep(50);
            int five = c.read(b);
            peer.close();
            Thread.sleep(50);
            int closed = c.read(b);
            System.out.println("퀴즈 2: " + none + " " + five + " " + closed);
        }
    }
}

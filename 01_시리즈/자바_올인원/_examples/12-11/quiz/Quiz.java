import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.util.concurrent.Future;

/** 12-11 퀴즈 2 확인: 비동기 채널의 Future와 진행 중인 읽기 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        try (ServerSocketChannel server = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
             AsynchronousSocketChannel ac = AsynchronousSocketChannel.open()) {
            ac.connect(server.getLocalAddress()).get();
            SocketChannel peer = server.accept();
            ByteBuffer buf = ByteBuffer.allocate(64);
            Future<Integer> f = ac.read(buf);
            System.out.print(f.isDone() + " ");
            try { ac.read(ByteBuffer.allocate(64)); } catch (ReadPendingException e) { System.out.print("RPE "); }
            peer.write(ByteBuffer.wrap("hello".getBytes()));
            System.out.print(f.get() + " ");
            System.out.println(f.isDone() + " " + buf.position());
            peer.close();
        }
    }
}

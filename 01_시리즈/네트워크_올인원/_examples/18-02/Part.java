import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;

/** 안 막히는 소켓에 10MB를 한 번에 써 봐요 */
class Part {
    public static void main(String[] args) throws Exception {
        try (var door = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0)); var out = SocketChannel.open(door.getLocalAddress()); var in = door.accept()) {
            out.configureBlocking(false); var big = ByteBuffer.allocateDirect(10_000_000);
            for (int i = 1; i <= 3; i++) { System.out.printf("%d번째 write   %,d바이트%n", i, out.write(big)); Thread.sleep(50); }
            in.read(ByteBuffer.allocate(5_000_000)); Thread.sleep(50);
            System.out.printf("상대가 읽은 뒤  %,d바이트, 아직 %,d바이트 남음%n", out.write(big), big.remaining());
        }
    }
}

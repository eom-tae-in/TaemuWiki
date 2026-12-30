import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;

/** 머리글과 본문을 한 번에 보내요. 리눅스에서는 writev가 돼요 */
class Gather {
    public static void main(String[] args) throws Exception {
        var door = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
        try (var out = SocketChannel.open(door.getLocalAddress()); var in = door.accept()) {
            ByteBuffer head = ByteBuffer.wrap("HTTP/1.1 200 OK\r\nContent-Length: 3\r\n\r\n".getBytes()), body = ByteBuffer.wrap("hi\n".getBytes());
            System.out.println(out.write(new ByteBuffer[]{head, body}) + "바이트를 한 번에 보냈어요");
        }
    }
}

import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;

/** ByteBuffer의 두 표시(position, limit)가 어떻게 움직이는지 봐요 */
class Buf {
    static void show(String what, ByteBuffer b) { System.out.printf("%-22s position %2d  limit %2d  남은 칸 %2d%n", what, b.position(), b.limit(), b.remaining()); }

    public static void main(String[] args) throws Exception {
        ByteBuffer b = ByteBuffer.allocate(10);          show("allocate(10)", b);
        b.put("bike12".getBytes());                      show("put(6바이트)", b);
        b.flip();                                        show("flip()", b);
        b.get(new byte[4]);                              show("get(4바이트)", b);
        b.compact();                                     show("compact()", b);
        b.clear();                                       show("clear()", b);

        try (var door = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0)); var out = SocketChannel.open(door.getLocalAddress()); var in = door.accept()) {
            ByteBuffer hello = ByteBuffer.allocate(1024).put("hello".getBytes()), got = ByteBuffer.allocate(2048);
            System.out.println("\nflip 없이 write      " + out.write(hello) + "바이트를 보냈어요");
            in.read(got); System.out.println("상대가 받은 첫 바이트   " + got.get(0) + " (h는 104예요)");
            hello.flip(); hello.limit(5); System.out.println("flip 하고 write       " + out.write(hello) + "바이트를 보냈어요");
        }
    }
}

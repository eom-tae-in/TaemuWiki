import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;

/** 할 일이 없는데 select()가 자꾸 깨어나는 두 가지 실수.  Spin.java good|write|eof */
class Spin {
    public static void main(String[] args) throws Exception {
        String how = args[0]; long end = System.nanoTime() + 1_000_000_000L; int woke = 0; var buf = ByteBuffer.allocate(100);
        try (var door = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0)); var sel = Selector.open()) {
            var mina = SocketChannel.open(door.getLocalAddress()); var s = door.accept(); s.configureBlocking(false);
            s.register(sel, how.equals("write") ? SelectionKey.OP_READ | SelectionKey.OP_WRITE : SelectionKey.OP_READ);       // 보낼 것이 없는데도 쓰기를 지켜봐요
            if (!how.equals("write")) mina.close();                                                                         // 손님이 떠나요
            long cpu = ProcessHandle.current().info().totalCpuDuration().get().toMillis();
            while (System.nanoTime() < end) {
                sel.select(100); woke++;
                for (var it = sel.selectedKeys().iterator(); it.hasNext(); ) {
                    var key = it.next(); it.remove(); buf.clear();
                    if (key.isReadable() && ((SocketChannel) key.channel()).read(buf) < 0 && how.equals("good")) key.channel().close();     // -1이면 닫아요
                }
            }
            System.out.printf("%-6s 1초 동안 %,9d번 깨어남, CPU %,4dms%n", how, woke, ProcessHandle.current().info().totalCpuDuration().get().toMillis() - cpu);
        }
    }
}

import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;

/** 스레드 하나로 여러 손님의 말을 되돌려 줘요. 덜 보낸 것은 손님마다 기억해요 */
class Echo {
    public static void main(String[] args) throws Exception {
        var sel = Selector.open(); var door = ServerSocketChannel.open().bind(new InetSocketAddress(8080)); door.configureBlocking(false);
        door.register(sel, SelectionKey.OP_ACCEPT);
        while (true) {
            sel.select();                                                        // 준비된 소켓이 생길 때까지 자요
            for (var it = sel.selectedKeys().iterator(); it.hasNext(); ) {
                var key = it.next(); it.remove();                                // 처리한 것은 직접 빼요
                try {
                    if (key.isAcceptable()) { var s = door.accept(); s.configureBlocking(false); s.register(sel, SelectionKey.OP_READ, ByteBuffer.allocate(8192)); }
                    else talk((SocketChannel) key.channel(), (ByteBuffer) key.attachment(), key);
                } catch (java.io.IOException e) { key.channel().close(); }       // 한 손님의 오류로 모두를 멈추지 않아요
            }
        }
    }
    static void talk(SocketChannel s, ByteBuffer mine, SelectionKey key) throws java.io.IOException {
        if (key.isReadable() && s.read(mine) < 0) { s.close(); return; }         // 상대가 닫았어요
        mine.flip(); s.write(mine); mine.compact();                              // 보낸 만큼 앞을 비우고 남은 것은 당겨 둬요
        int want = mine.position() > 0 ? SelectionKey.OP_WRITE : 0;              // 남은 것이 있을 때만 쓰기를 지켜봐요
        key.interestOps(want | (mine.hasRemaining() ? SelectionKey.OP_READ : 0));    // 버퍼가 차면 그만 읽어요
    }
}

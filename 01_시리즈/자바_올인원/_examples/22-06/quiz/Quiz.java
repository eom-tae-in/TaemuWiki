import java.nio.ByteBuffer;
import java.nio.channels.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ByteBuffer buf = ByteBuffer.allocate(8);
        buf.put("abc".getBytes());
        buf.flip();
        System.out.print(buf.position() + "/" + buf.limit() + " ");
        buf.get();
        buf.compact();
        System.out.print(buf.position() + "/" + buf.limit() + " ");
        buf.put("de".getBytes());
        buf.flip();
        byte[] rest = new byte[buf.remaining()];
        buf.get(rest);
        System.out.println(new String(rest));

        try (Selector sel = Selector.open(); SocketChannel ch = SocketChannel.open()) {
            try {
                ch.register(sel, SelectionKey.OP_READ);
            } catch (IllegalBlockingModeException e) {
                System.out.println("IllegalBlockingModeException");
            }
            ch.configureBlocking(false);
            SelectionKey k = ch.register(sel, SelectionKey.OP_READ | SelectionKey.OP_WRITE);
            System.out.print(k.interestOps() + " " + ch.validOps() + " " + (k.interestOps() & SelectionKey.OP_ACCEPT) + " " + k.isValid());
            k.cancel();
            System.out.println(" " + k.isValid());
        }
    }
}

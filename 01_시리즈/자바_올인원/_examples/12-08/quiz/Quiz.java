import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** 12-08 퀴즈 1·2 확인 */
public class Quiz {
    public static void main(String[] args) {
        ByteBuffer b = ByteBuffer.allocate(10);
        b.put("hello".getBytes());
        b.flip();
        b.get(); b.get();
        b.compact();
        System.out.println("퀴즈 1: " + b.position() + " " + b.limit() + " " + b.remaining());

        ByteBuffer s = ByteBuffer.allocate(4);
        s.putShort((short) 0x0102);
        s.flip();
        s.order(ByteOrder.LITTLE_ENDIAN);
        System.out.println("퀴즈 2: " + s.getShort() + " " + s.remaining());
    }
}

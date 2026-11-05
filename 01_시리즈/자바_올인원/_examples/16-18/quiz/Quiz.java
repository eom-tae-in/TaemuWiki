import java.lang.management.*;
import java.nio.ByteBuffer;

public class Quiz {
    static final BufferPoolMXBean DIRECT = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream()
            .filter(b -> b.getName().equals("direct")).findFirst().orElseThrow();

    static String state() { return DIRECT.getCount() + "/" + (DIRECT.getMemoryUsed() >> 20); }

    public static void main(String[] args) throws Exception {
        String before = state();
        ByteBuffer a = ByteBuffer.allocateDirect(4 << 20);
        ByteBuffer b = a.slice(0, 1 << 20);
        ByteBuffer c = ByteBuffer.allocate(4 << 20);
        String during = state();
        System.out.print(before + " " + during + " " + b.isDirect() + "," + c.isDirect() + " ");
        a = null;
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(50); }
        String afterA = state();
        b = null;
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(50); }
        System.out.println(afterA + " " + state());
    }
}

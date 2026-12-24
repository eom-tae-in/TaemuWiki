import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * 16-14 7절 — 같은 메모리 한도(256 MiB) 안에서, 힙이 모자라 죽는 것과 커널이 죽이는 것의 차이.
 * 힙에 인자로 받은 만큼, 힙 밖(다이렉트 버퍼)에 80 MiB를 붙잡는다. 실행은 oomkill.sh로(도커 필요).
 */
public class OomKill {
    static final List<Object> KEEP = new ArrayList<>();

    public static void main(String[] args) {
        int heapMiB = Integer.parseInt(args[0]);
        System.out.println("최대 힙 " + (Runtime.getRuntime().maxMemory() >> 20) + " MiB, 옵션 "
                + ManagementFactory.getRuntimeMXBean().getInputArguments());
        for (int i = 0; i < heapMiB; i++) {
            byte[] b = new byte[(1 << 20) - 64];                 // 배열 머리까지 합쳐 1 MiB 안쪽
            java.util.Arrays.fill(b, (byte) 1);                  // 실제로 써야 RSS로 잡힌다
            KEEP.add(b);
        }
        System.out.println("힙 " + heapMiB + " MiB 잡음");
        for (int i = 0; i < 80; i++) {
            ByteBuffer b = ByteBuffer.allocateDirect(1 << 20);
            while (b.hasRemaining()) b.put((byte) 1);
            KEEP.add(b);
        }
        System.out.println("다이렉트 80 MiB 잡음 — 끝까지 옴");
    }
}

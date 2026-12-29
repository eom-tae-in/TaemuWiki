import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** 같은 200줄을 쓰되, 디스크까지 내려 달라고 부탁하는 횟수만 바꾼다. */
public class Durable {
    static final int LINES = 200;
    // region write
    static double write(int linesPerForce) throws Exception {
        Path file = Files.createTempFile("durable", ".log");
        try (FileChannel ch = FileChannel.open(file, StandardOpenOption.WRITE)) {
            byte[] line = "R1,A,B17,HELD,8\n".getBytes(StandardCharsets.UTF_8);
            long t0 = System.nanoTime();
            for (int i = 1; i <= LINES; i++) {
                // 운영체제의 페이지 캐시까지
                ch.write(ByteBuffer.wrap(line));
                // 저장 장치까지
                if (linesPerForce > 0 && i % linesPerForce == 0) ch.force(true);
            }
            return (System.nanoTime() - t0) / 1e6;
        } finally { Files.delete(file); }
    }
    // endregion
    public static void main(String[] args) throws Exception {
        write(0); write(1);
        for (int per : new int[]{0, 200, 20, 1}) {
            double[] t = new double[5]; for (int i = 0; i < 5; i++) t[i] = write(per); Arrays.sort(t);
            System.out.printf("%-28s force %3d번   200줄에 %8.2fms   줄당 %7.3fms%n",
                    per == 0 ? "부탁하지 않음" : per + "줄마다 디스크까지 부탁", per == 0 ? 0 : LINES / per, t[2], t[2] / LINES);
        }
    }
}

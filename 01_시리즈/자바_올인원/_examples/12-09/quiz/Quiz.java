import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;

/** 12-09 퀴즈 2 확인 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Path f = Files.createTempFile("q", ".bin");
        Files.write(f, new byte[100]);
        MappedByteBuffer m;
        try (FileChannel ch = FileChannel.open(f, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            m = ch.map(FileChannel.MapMode.READ_WRITE, 10, 50);
        }
        m.put((byte) 1);
        System.out.println("퀴즈 2: " + m.position() + " " + m.limit() + " " + m.capacity() + " " + m.isDirect() + " " + Files.readAllBytes(f)[10]);
        Files.delete(f);
    }
}

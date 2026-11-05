import java.io.*;
import java.nio.file.*;

/** 12-01 퀴즈 1 확인 */
public class Quiz {
    public static void main(String[] args) throws IOException {
        Path p = Path.of("q.txt");
        try (FileOutputStream fos = new FileOutputStream(p.toFile());
             BufferedOutputStream bos = new BufferedOutputStream(fos)) {
            bos.write("hello".getBytes());
            long a = Files.size(p);
            fos.write("!".getBytes());
            long b = Files.size(p);
            bos.flush();
            System.out.println(a + " " + b + " " + Files.size(p) + " " + Files.readString(p));
        }
        Files.delete(p);
    }
}

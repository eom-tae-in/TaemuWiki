import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** 12-03 퀴즈 1·2 확인 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        // 퀴즈 1: 어느 쪽이 예외를 던지나
        Path p = Path.of("q.txt");
        Files.write(p, new byte[]{'o', 'k', (byte) 0xC0});
        String a;
        try (Reader r = new FileReader(p.toFile(), StandardCharsets.UTF_8)) { a = new BufferedReader(r).readLine(); }
        String b;
        try { b = Files.readString(p); } catch (IOException e) { b = e.getClass().getSimpleName(); }
        System.out.println("퀴즈 1: " + a.length() + " " + b);
        Files.delete(p);

        // 퀴즈 2
        byte[] cut = "가".getBytes(StandardCharsets.UTF_8);           // EA B0 80
        String s = new String(cut, 0, 2, StandardCharsets.UTF_8);       // 앞 2바이트만
        System.out.println("퀴즈 2: " + "가".getBytes(StandardCharsets.ISO_8859_1).length + " " + s.length() + " " + (int) s.charAt(0));
    }
}

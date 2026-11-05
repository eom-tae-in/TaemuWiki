import java.io.*;
import java.nio.file.*;
import java.util.stream.*;

/** 닫지 않은 자원은 새요: 열린 파일 디스크립터(fd) 수를 세어 보기 (리눅스 /proc/self/fd, macOS /dev/fd) */
public class Leak {
    static long openFds() throws IOException {
        Path fdDir = Files.isDirectory(Path.of("/proc/self/fd")) ? Path.of("/proc/self/fd") : Path.of("/dev/fd");
        try (Stream<Path> s = Files.list(fdDir)) { return s.count(); }
    }
    public static void main(String[] args) throws Exception {
        Path f = Files.createTempFile("leak", ".txt");
        Files.writeString(f, "a\nb\nc\n");
        System.out.println("시작: 열린 fd " + openFds() + "개");

        for (int i = 0; i < 500; i++) {
            long n = Files.lines(f).count();                    // 닫지 않음!
        }
        System.out.println("Files.lines를 닫지 않고 500번 → 열린 fd " + openFds() + "개");

        System.gc(); Thread.sleep(500);                         // GC가 돌면 Cleaner가 "언젠가" 닫아 줌
        System.out.println("System.gc() 후            → 열린 fd " + openFds() + "개  (GC 전까지는 새고 있었음)");

        for (int i = 0; i < 500; i++) {
            try (Stream<String> lines = Files.lines(f)) { long n = lines.count(); }
        }
        System.out.println("try-with-resources로 500번 → 열린 fd " + openFds() + "개");
        Files.delete(f);
    }
}

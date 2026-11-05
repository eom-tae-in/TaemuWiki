import java.nio.file.*;
import java.util.stream.Stream;

/** 12-06 퀴즈 2 확인 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("q");
        Files.writeString(root.resolve("a.txt"), "a");
        Files.createDirectory(root.resolve("d"));
        Files.writeString(root.resolve("d/b.txt"), "b");
        long w1, l, w;
        try (Stream<Path> s = Files.walk(root, 1)) { w1 = s.count(); }
        try (Stream<Path> s = Files.list(root)) { l = s.count(); }
        try (Stream<Path> s = Files.walk(root)) { w = s.count(); }
        System.out.println("퀴즈 2: " + w1 + " " + l + " " + w);
        try (Stream<Path> s = Files.walk(root)) { s.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
    }
}

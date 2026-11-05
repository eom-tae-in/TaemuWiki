import java.nio.file.*;
import java.util.*;

public class Quiz {
    public static void main(String[] args) {
        Path base = Path.of("/srv/uploads");
        for (String in : List.of("a/../b.txt", "../uploads2/x", "/etc/passwd", "..\\x")) {
            Path p = base.resolve(in).normalize();
            System.out.println(p + " " + p.startsWith(base) + " " + p.toString().startsWith(base.toString()));
        }
        int len = Integer.MAX_VALUE;
        System.out.println((10 + len > 100) + " " + (len > 100 - 10));
    }
}

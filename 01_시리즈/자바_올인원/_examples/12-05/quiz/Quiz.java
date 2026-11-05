import java.nio.file.*;

/** 12-05 퀴즈 1·2 확인 */
public class Quiz {
    public static void main(String[] args) {
        Path base = Path.of("/a/b");
        System.out.println("퀴즈 1: " + base.resolve("/c") + " " + base.resolve("c/../d").normalize() + " " + Path.of("/a/b/c").relativize(Path.of("/a/x")));
        System.out.println("퀴즈 2: " + Path.of("/home/user").startsWith("/home/us") + " " + "/home/user".startsWith("/home/us")
                + " " + Path.of("/home/user/../admin").startsWith("/home/user"));
    }
}

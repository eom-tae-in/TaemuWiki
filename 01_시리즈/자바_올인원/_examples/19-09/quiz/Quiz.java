import java.net.*;
import java.nio.file.*;
import java.util.*;

public class Quiz {
    static final List<String> LOG = new ArrayList<>();
    public interface Plugin { String id(); }
    public static class A implements Plugin { public A() { LOG.add("new A"); } public String id() { return "a"; } }
    public static class B implements Plugin { public B() { LOG.add("new B"); } public String id() { return "b"; } }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("spi");
        Path f = dir.resolve("META-INF/services/Quiz$Plugin");
        Files.createDirectories(f.getParent());
        Files.writeString(f, "Quiz$B\n# Quiz$A\nQuiz$A\nQuiz$B\n");
        ServiceLoader<Plugin> sl = ServiceLoader.load(Plugin.class,
                new URLClassLoader(new URL[] { dir.toUri().toURL() }, Quiz.class.getClassLoader()));
        System.out.println(sl.stream().map(p -> p.type().getSimpleName()).toList() + " " + LOG);
        List<String> ids = new ArrayList<>();
        for (Plugin p : sl) ids.add(p.id());
        System.out.println(ids + " " + LOG);
        ids.clear();
        for (Plugin p : sl) ids.add(p.id());
        System.out.println(ids + " " + LOG);
    }
}

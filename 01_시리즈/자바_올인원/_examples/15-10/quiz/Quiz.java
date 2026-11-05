import java.net.*;
import java.nio.file.*;

public class Quiz {
    public static int hits;

    public static void main(String[] args) throws Exception {
        URL[] here = { Path.of(System.getProperty("java.class.path")).toUri().toURL() };
        ClassLoader child = new URLClassLoader("child", here, Quiz.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String n, boolean r) throws ClassNotFoundException {
                if (!n.equals("Quiz")) return super.loadClass(n, r);
                synchronized (getClassLoadingLock(n)) {
                    Class<?> c = findLoadedClass(n);
                    return c != null ? c : findClass(n);        // Quiz만 자식 먼저
                }
            }
        };
        Class<?> c = child.loadClass("Quiz");
        c.getField("hits").setInt(null, 5);
        hits++;
        Object o = c.getConstructor().newInstance();
        System.out.println(hits + " " + c.getField("hits").getInt(null) + " " + (o instanceof Quiz)
                + " " + c.getName().equals(Quiz.class.getName()) + " " + (child.loadClass("Quiz") == c));
    }
}

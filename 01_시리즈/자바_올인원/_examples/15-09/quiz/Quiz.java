import java.net.*;
import java.nio.file.*;

public class Quiz {
    static { System.out.print("init(" + Quiz.class.getClassLoader().getName() + ") "); }

    public static void main(String[] args) throws Exception {
        URL[] here = { Path.of(System.getProperty("java.class.path")).toUri().toURL() };
        ClassLoader l1 = new URLClassLoader("L1", here, Quiz.class.getClassLoader());
        ClassLoader l2 = new URLClassLoader("L2", here, null);
        Class<?> a = l1.loadClass("Quiz");
        Class<?> b = l2.loadClass("Quiz");
        System.out.print((a == Quiz.class) + " " + (b == Quiz.class) + " ");
        Class.forName("Quiz", true, l2);
        Class.forName("Quiz", true, l2);
        System.out.println((l2.loadClass("Quiz") == b) + " " + (l2.loadClass("java.lang.String") == String.class));
    }
}

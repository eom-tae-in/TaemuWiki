import java.lang.management.ManagementFactory;
import java.lang.management.ClassLoadingMXBean;
import java.util.stream.IntStream;

public class Quiz {
    public static void main(String[] args) {
        ClassLoadingMXBean cl = ManagementFactory.getClassLoadingMXBean();
        int before = cl.getLoadedClassCount();
        int sum = IntStream.rangeClosed(1, 100).map(i -> i * 2).sum();
        int after = cl.getLoadedClassCount();
        System.out.println(sum + " " + (after - before));
    }
}

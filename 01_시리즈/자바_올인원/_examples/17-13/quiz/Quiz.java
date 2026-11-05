import java.lang.management.*;
import java.util.stream.Collectors;

public class Quiz {
    public static void main(String[] args) {
        String gcs = ManagementFactory.getGarbageCollectorMXBeans().stream().map(GarbageCollectorMXBean::getName).collect(Collectors.joining("+"));
        long heapMiB = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getMax() >> 20;
        System.out.println(Runtime.getRuntime().availableProcessors() + " " + gcs + " " + heapMiB);
    }
}

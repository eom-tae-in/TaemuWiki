import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;

public class Quiz {
    public static void main(String[] args) {
        HotSpotDiagnosticMXBean hs = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        long xmx = Long.parseLong(hs.getVMOption("MaxHeapSize").getValue());
        long max = Runtime.getRuntime().maxMemory();
        System.out.println((xmx >> 20) + " " + (max >> 20) + " " + hs.getVMOption("MaxHeapSize").getOrigin());
    }
}

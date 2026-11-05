import java.lang.management.ManagementFactory;
import com.sun.management.HotSpotDiagnosticMXBean;

public class Quiz {
    public static void main(String[] args) {
        HotSpotDiagnosticMXBean hs = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        hs.setVMOption("HeapDumpOnOutOfMemoryError", "true");          // jcmd <pid> VM.set_flag 과 같은 일
        var opt = hs.getVMOption("HeapDumpOnOutOfMemoryError");
        System.out.println(opt.getValue() + " " + opt.getOrigin() + " " + opt.isWriteable());
        try {
            hs.setVMOption("MaxHeapSize", "1073741824");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }
}

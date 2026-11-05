import java.lang.management.ManagementFactory;
import com.sun.management.HotSpotDiagnosticMXBean;

public class Quiz {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            var o = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).getVMOption("MaxHeapSize");
            System.out.println(args[0] + " " + (Long.parseLong(o.getValue()) >> 20) + "MB");
            return;
        }
        String java = ProcessHandle.current().info().command().orElseThrow();
        String cp = System.getProperty("java.class.path");
        for (String under : new String[] { null, "-Xmx32m" }) {
            ProcessBuilder pb = new ProcessBuilder(java, "-Xmx64m", "-Xmx128m", "-cp", cp, "Quiz", under == null ? "A" : "B");
            pb.environment().put("JAVA_TOOL_OPTIONS", "-Xmx256m");
            pb.environment().put("JDK_JAVA_OPTIONS", "-Xmx512m");
            pb.environment().remove("_JAVA_OPTIONS");
            if (under != null) pb.environment().put("_JAVA_OPTIONS", under);
            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT).redirectError(ProcessBuilder.Redirect.DISCARD).start().waitFor();
        }
    }
}

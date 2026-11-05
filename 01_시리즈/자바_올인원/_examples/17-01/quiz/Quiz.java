import java.lang.management.*;

public class Quiz {
    public static void main(String[] args) {
        CompilationMXBean jit = ManagementFactory.getCompilationMXBean();
        System.out.println((jit == null ? "none" : jit.getName()) + " | " + System.getProperty("java.vm.info"));
    }
}

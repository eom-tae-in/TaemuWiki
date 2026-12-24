package quality.ch35;

import org.junit.jupiter.api.extension.*;

import java.lang.management.ManagementFactory;
import java.time.*;
import java.util.*;

/** 처음 실패한 순간의 조건을 적어 둬요. 다시 돌리면 사라지는 것들이에요. */
public class Evidence implements TestWatcher, BeforeTestExecutionCallback {
    private static final List<String> order = Collections.synchronizedList(new ArrayList<>());

    // #region evidence
    @Override public void beforeTestExecution(ExtensionContext c) {
        order.add(c.getDisplayName());
    }

    @Override public void testFailed(ExtensionContext c, Throwable cause) {
        System.out.println("실패: " + c.getDisplayName() + " / " + cause.getMessage());
        System.out.println("  시드 " + setting(c, "execution.order.random.seed")
                + ", 시간대 " + ZoneId.systemDefault());
        System.out.println("  앞에서 돈 것 " + order.subList(0, order.size() - 1));
        System.out.println("  병렬 " + setting(c, "execution.parallel.enabled")
                + ", 코어 " + Runtime.getRuntime().availableProcessors());
        System.out.println("  살아 있는 스레드 " + liveThreads());
    }
    // #endregion
    private static String setting(ExtensionContext c, String name) { return c.getConfigurationParameter("junit.jupiter." + name).orElse("정하지 않음"); }
    private static List<String> liveThreads() {
        return Thread.getAllStackTraces().keySet().stream().filter(t -> !t.isDaemon() && !t.getName().equals("main") && !t.getName().equals("DestroyJavaVM")).map(Thread::getName).sorted().toList();
    }
}

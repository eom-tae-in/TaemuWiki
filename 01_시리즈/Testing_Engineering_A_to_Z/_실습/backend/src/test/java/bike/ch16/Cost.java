package bike.ch16;

import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.core.*;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.springframework.context.ApplicationContext;

/** 새 JVM에서 테스트 클래스 하나를 두 번 돌려 걸린 시간을 재요. 두 번째는 만든 것을 다시 써요. */
public class Cost {
    static int beans;
    static void beans(ApplicationContext c) { beans = c.getBeanDefinitionCount(); }

    public static void main(String[] args) throws Exception {
        if (args[1].equals("db")) {
            long t = System.nanoTime();
            var field = Class.forName("bike.MySqlConfig").getDeclaredField("DB");
            field.setAccessible(true);
            ((org.testcontainers.mysql.MySQLContainer) field.get(null)).start();
            System.out.printf("MySQL 준비 %.1f초%n", (System.nanoTime() - t) / 1e9);
        }
        double first = run(args[0]), again = run(args[0]);
        System.out.printf("%s | 처음 %.1f초 | 다시 %.2f초 | 빈 %d개%n", args[0], first, again, beans);
        System.exit(0);
    }
    static double run(String name) throws Exception {
        var request = LauncherDiscoveryRequestBuilder.request().selectors(DiscoverySelectors.selectClass(Class.forName("bike.ch16.ScopeTests$" + name))).build();
        var summary = new SummaryGeneratingListener();
        long t = System.nanoTime();
        LauncherFactory.create().execute(request, summary);
        double seconds = (System.nanoTime() - t) / 1e9;
        if (summary.getSummary().getTestsSucceededCount() != 1) throw new IllegalStateException("통과하지 않았어요: " + summary.getSummary().getFailures().stream().map(f -> f.getException().toString()).toList());
        return seconds;
    }
}

package shop;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;

import java.util.*;

import static org.junit.platform.engine.discovery.DiscoverySelectors.*;

/** 진짜 Jupiter 엔진을 런처로 돌리고 결과를 나무로 찍는다. 실행: mvn -q test-compile exec:exec */
public class JupiterLab {
    static void run(String title, boolean tree, org.junit.platform.engine.DiscoverySelector... what) {
        System.out.println(title);
        Launcher launcher = LauncherFactory.create();
        LauncherDiscoveryRequest req = LauncherDiscoveryRequestBuilder.request().selectors(what).build();
        Map<String, Integer> sum = new TreeMap<>();
        launcher.execute(req, new TestExecutionListener() {
            TestPlan plan;
            int depth(TestIdentifier id) { int d = 0; for (var p = plan.getParent(id); p.isPresent(); p = plan.getParent(p.get())) d++; return d; }
            void line(TestIdentifier id, String s) { if (tree && depth(id) > 0) System.out.println("  ".repeat(depth(id)) + id.getDisplayName() + s); }
            @Override public void testPlanExecutionStarted(TestPlan p) { plan = p; }
            @Override public void executionStarted(TestIdentifier id) { if (id.isContainer()) line(id, ""); }
            @Override public void executionSkipped(TestIdentifier id, String why) { sum.merge("SKIPPED", 1, Integer::sum); line(id, " → SKIPPED — " + why); }
            @Override public void executionFinished(TestIdentifier id, TestExecutionResult r) {
                if (!id.isTest()) return;
                sum.merge(r.getStatus().name(), 1, Integer::sum);
                String msg = r.getThrowable().map(t -> " — " + t.getClass().getSimpleName() + ": " + String.valueOf(t.getMessage()).replaceAll("\\s*\\R\\s*", " / ")).orElse("");
                if (tree) line(id, " → " + r.getStatus() + msg);
                else if (r.getStatus() != TestExecutionResult.Status.SUCCESSFUL) System.out.println("    " + id.getDisplayName() + " → " + r.getStatus() + msg);
            }
        });
        System.out.println("  요약: " + sum + "\n");
    }

    public static void main(String[] args) {
        run("④ 4·5절의 할인 계산기 테스트", true, selectClass(PriceCalculatorTest.class));
        run("⑤ 생명주기 — 기본(PER_METHOD)", false, selectClass(LifecycleTests.PerMethod.class));
        run("   생명주기 — PER_CLASS", false, selectClass(LifecycleTests.PerClass.class));
        run("⑥ 확장 — 감싸는 순서와 매개변수 주입", false, selectClass(ExtensionTests.OrderTest.class));
        run("   채워 줄 확장이 없는 매개변수", false, selectClass(ExtensionTests.NoResolver.class));
        run("⑦ JUnit 4 인자 순서로 남은 단언", true, selectClass(MigrationTests.class));
    }
}

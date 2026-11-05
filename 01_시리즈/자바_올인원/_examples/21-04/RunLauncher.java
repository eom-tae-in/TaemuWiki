import org.junit.platform.engine.TestEngine;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;
import org.junit.platform.launcher.listeners.*;

import java.util.*;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

// IDE·빌드 도구가 하는 일을 직접: 런처에게 "이 클래스의 테스트를 찾아서 실행해 줘"
public class RunLauncher {
    public static void main(String[] a) {
        System.out.println("ServiceLoader가 찾은 엔진: " + ServiceLoader.load(TestEngine.class).stream().map(p -> p.get().getId()).toList());
        LauncherDiscoveryRequest req = LauncherDiscoveryRequestBuilder.request().selectors(selectClass("shop.CalcTests")).build();
        Launcher launcher = LauncherFactory.create();
        TestPlan plan = launcher.discover(req);
        System.out.println("── 찾기(discover) 결과: 테스트 계획 나무");
        for (TestIdentifier root : plan.getRoots()) print(plan, root, "  ");
        System.out.println("── 실행(execute)");
        SummaryGeneratingListener summary = new SummaryGeneratingListener();
        TestExecutionListener events = new TestExecutionListener() {
            @Override public void executionFinished(TestIdentifier id, TestExecutionResult r) {
                if (!id.isTest()) return;
                String why = r.getThrowable().map(t -> " — " + t.getClass().getSimpleName() + ": " + t.getMessage()).orElse("");
                System.out.println("  " + id.getDisplayName() + " → " + r.getStatus() + why);
            }
        };
        launcher.execute(req, summary, events);
        var s = summary.getSummary();
        System.out.printf("── 요약: 찾음 %d, 성공 %d, 실패 %d%n", s.getTestsFoundCount(), s.getTestsSucceededCount(), s.getTestsFailedCount());
    }

    static void print(TestPlan plan, TestIdentifier id, String indent) {
        System.out.println(indent + (id.isTest() ? "· " : "▸ ") + id.getDisplayName() + "   " + id.getUniqueId());
        for (TestIdentifier c : plan.getChildren(id)) print(plan, c, indent + "  ");
    }
}

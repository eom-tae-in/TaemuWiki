package study.tool;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;

/**
 * 테스트를 골라 실행하고 결과를 한 줄씩 적어요. 실패가 있으면 종료 코드 1로 끝나요.
 * 스택 트레이스는 테스트 코드의 줄 하나만 남겨요. 전체를 보려면 -Dshow.trace=full을 붙여요.
 */
public final class Show {
    public static void main(String[] args) {
        var request = LauncherDiscoveryRequestBuilder.request();
        for (String a : args) {
            if (a.contains("=")) request.configurationParameter(a.split("=", 2)[0], a.split("=", 2)[1]);
            else request.selectors(a.contains("#") ? selectMethod(a) : selectClass(a));
        }
        var printer = new Printer();
        LauncherFactory.create().execute(request.build(), printer);
        System.out.printf("발견 %d, 성공 %d, 실패 %d, 건너뜀 %d%n",
                printer.found, printer.passed, printer.failed, printer.skipped);
        System.exit(printer.failed > 0 ? 1 : 0);
    }

    static final class Printer implements TestExecutionListener {
        int found, passed, failed, skipped;
        private TestPlan plan;

        @Override public void testPlanExecutionStarted(TestPlan plan) { this.plan = plan; }

        @Override public void executionSkipped(TestIdentifier id, String reason) {
            if (id.isTest()) { found++; skipped++; say("- " + name(id) + "  (건너뜀: " + reason + ")"); }
            else say("- " + name(id) + "  (통째로 건너뜀: " + reason + ")");
        }

        @Override public void executionFinished(TestIdentifier id, TestExecutionResult result) {
            boolean ok = result.getStatus() == TestExecutionResult.Status.SUCCESSFUL;
            if (id.isTest()) {
                found++;
                if (ok) passed++; else failed++;
                say((ok ? "✓ " : "✕ ") + name(id));
            } else if (!ok) {
                failed++;
                say("✕ " + name(id) + "  (테스트가 아니라 준비나 정리에서 실패)");
            }
            result.getThrowable().ifPresent(this::explain);
        }

        private void explain(Throwable t) {
            describe(t).lines().filter(line -> !line.matches("\\s+(at |\\.\\.\\. ).*")).limit(24).forEach(line -> say("    " + line));
            if ("full".equals(System.getProperty("show.trace"))) { t.printStackTrace(System.out); return; }
            for (StackTraceElement e : t.getStackTrace()) {
                if (e.getClassName().matches("(study|bike)\\..*") && !e.getClassName().startsWith("study.tool")) {
                    say("    at " + e.getFileName() + ":" + e.getLineNumber());
                    return;
                }
            }
        }

        private static String describe(Throwable t) {
            String type = t.getClass().getSimpleName().isEmpty() ? t.getClass().getName() : t.getClass().getSimpleName();
            return type + (t.getMessage() == null ? "" : ": " + t.getMessage().strip());
        }

        /** 클래스 이름은 빼고 "안쪽 묶음 > 테스트 > 사례"로 적어요. */
        private String name(TestIdentifier id) {
            Deque<String> names = new ArrayDeque<>();
            TestIdentifier at = id;
            while (at != null && plan.getParent(at).isPresent()) {
                names.addFirst(at.getDisplayName().replaceAll("\\(\\)$", ""));
                at = plan.getParent(at).get();
            }
            List<String> list = new ArrayList<>(names);
            return String.join(" > ", list.size() > 1 ? list.subList(1, list.size()) : list);
        }

        private static void say(String line) { System.out.println(line); }
    }
}

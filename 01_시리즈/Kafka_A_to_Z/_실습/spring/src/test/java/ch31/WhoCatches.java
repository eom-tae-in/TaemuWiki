package ch31;

import static lab.Lab.*;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.util.*;
import org.junit.platform.engine.*;
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;

/** 버그를 하나씩 켜고 모든 시험을 돌려서, 어느 시험이 잡는지 표로 만들어요. */
public class WhoCatches {
    static final Map<String, Class<?>> LEVELS = new LinkedHashMap<>();
    static { LEVELS.put("단위", UnitTest.class); LEVELS.put("Topology", TopologyTest.class); LEVELS.put("내장", EmbeddedTest.class); LEVELS.put("컨테이너", ContainerTest.class); LEVELS.put("실습", LabBrokerTest.class); LEVELS.put("죽이기", KillTest.class); }

    public static void main(String[] args) {
        if (System.getenv("LEVEL") != null) LEVELS.keySet().retainAll(List.of(System.getenv("LEVEL").split(",")));
        if (args.length > 0) { System.setProperty("strict", "true"); LEVELS.keySet().retainAll(List.of("내장")); }
        var head = new StringBuilder(wide("켠 버그", 14)); for (String l : LEVELS.keySet()) head.append(wide(l, 11)); say("%s", head);
        for (String bug : System.getenv("BUG") != null ? List.of(System.getenv("BUG")) : args.length > 0 ? List.of("없음", "빠진 토픽") : List.of("없음", "계산", "변환기", "파티션 수", "빠진 토픽", "저장 먼저")) {
            System.setProperty("bug", bug);
            var line = new StringBuilder(wide(bug, 14)); var why = new ArrayList<String>();
            for (var level : LEVELS.entrySet()) {
                var failed = new ArrayList<Throwable>();
                LauncherFactory.create().execute(LauncherDiscoveryRequestBuilder.request().selectors(selectClass(level.getValue())).build(), new TestExecutionListener() {
                    @Override public void executionFinished(TestIdentifier id, TestExecutionResult r) { r.getThrowable().ifPresent(failed::add); } });
                line.append(wide(failed.isEmpty() ? "통과" : "잡음", 11));
                if (!failed.isEmpty()) { Throwable c = failed.get(0); while (c.getCause() != null) c = c.getCause(); why.add(wide(level.getKey(), 11) + reason(c)); }
            }
            say("%s", line); for (String w : why) say("    %s", w);
        }
        if (LEVELS.containsKey("컨테이너")) ContainerTest.broker.stop();
        System.exit(0);
    }

    /** 단언이 틀린 것이면 그 말만, 다른 예외면 이름과 첫 줄을 두 줄로 적어요. */
    static String reason(Throwable c) {
        String said = String.valueOf(c.getMessage()).lines().findFirst().orElse("");
        return c instanceof AssertionError ? said : c.getClass().getSimpleName() + "\n" + " ".repeat(15) + said;
    }
}

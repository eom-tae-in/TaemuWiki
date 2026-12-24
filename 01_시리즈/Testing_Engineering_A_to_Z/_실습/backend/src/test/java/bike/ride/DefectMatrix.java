package bike.ride;

import broken.ride.Defects;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/** 결함을 하나씩 켜고 여섯 테스트를 모두 돌려, 누가 무엇을 잡는지 표로 적어요. 걸리는 시간도 따로 재요. */
public class DefectMatrix {
    static final List<Class<?>> TESTS = List.of(FeeRuleTests.class, UnlockDeskTests.class, FeeDeskTests.class, ReturnDeskTests.class, RewardOnceTests.class, JourneyTests.class);

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args[0]); return; }
        System.out.println("테스트, 혼자 돌 때의 초, " + String.join(", ", Defects.ALL));
        var seconds = new LinkedHashMap<String, Long>();
        for (var t : TESTS) { long from = System.nanoTime(); run(t.getName(), "없음"); seconds.put(t.getSimpleName(), Math.round((System.nanoTime() - from) / 1e9)); }
        long at = System.nanoTime(); run("모두", "없음");
        long together = Math.round((System.nanoTime() - at) / 1e9);
        var caught = new LinkedHashMap<String, String>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var jobs = new LinkedHashMap<String, Future<String>>();
            var all = new ArrayList<>(List.of("없음")); all.addAll(Defects.ALL);
            for (String d : all) jobs.put(d, pool.submit(() -> run("모두", d)));
            for (var j : jobs.entrySet()) caught.put(j.getKey(), j.getValue().get());
        }
        if (!caught.get("없음").isBlank()) throw new AssertionError("결함이 없는데 실패: " + caught.get("없음"));
        for (var t : TESTS) {
            var line = new StringJoiner(", ").add(t.getSimpleName()).add(seconds.get(t.getSimpleName()).toString());
            for (String d : Defects.ALL) line.add(caught.get(d).contains(t.getSimpleName()) ? "잡음" : "놓침");
            System.out.println(line);
        }
        System.out.println("여섯을 한 번에 켜서 돌리면 " + together + "초");
    }
    /** 새 JVM에서 돌리고, 확인이 틀려서 실패한 테스트 클래스의 이름을 받아요. */
    static String run(String what, String defect) throws Exception {
        String agent = Arrays.stream(System.getProperty("java.class.path").split(":")).filter(p -> p.contains("/mockito-core-")).findFirst().orElseThrow();
        var p = new ProcessBuilder("java", "-javaagent:" + agent, "-Ddefect=" + defect, "-Dstdout.encoding=UTF-8", "-Xshare:off", "-cp", System.getProperty("java.class.path"), DefectMatrix.class.getName(), what).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new AssertionError(what + " " + defect + ": " + out);
        return String.join(" ", out.lines().filter(l -> l.startsWith("잡음 ")).map(l -> l.substring(3)).toList());
    }
    static void child(String what) throws Exception {
        var request = LauncherDiscoveryRequestBuilder.request();
        if (what.equals("모두")) TESTS.forEach(t -> request.selectors(selectClass(t))); else request.selectors(selectClass(what));
        var bad = new TreeSet<String>(); var broken = new ArrayList<String>();
        LauncherFactory.create().execute(request.build(), new TestExecutionListener() {
            @Override public void executionFinished(TestIdentifier id, TestExecutionResult r) {
                if (r.getStatus() == TestExecutionResult.Status.SUCCESSFUL) return;
                Throwable t = r.getThrowable().orElseThrow();
                String where = id.getUniqueId().replaceAll(".*\\[class:([\\w.]+)].*", "$1").replaceAll(".*\\.", "");
                if (t instanceof AssertionError) bad.add(where); else broken.add(where + " " + t);       // 준비가 안 된 것은 잡은 것이 아니에요
            }
        });
        bad.forEach(b -> System.out.println("잡음 " + b));
        broken.forEach(b -> System.out.println("오류 " + b));
        System.out.flush();
        System.exit(broken.isEmpty() ? 0 : 3);
    }
}

package quality.ch35;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.*;

/** 한 번에 한 가지만 바꿔 열 번씩 돌리고, 테스트마다 몇 번 실패했는지 세요. 실행마다 새 JVM이에요. */
public class Trace {
    static final int TIMES = 10;
    static String which = "shaky.AShaky";
    static final String ORDER = "junit.jupiter.testmethod.order.default=org.junit.jupiter.api.MethodOrderer$";

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("steady")) which = "steady.ASteady";
        var results = new LinkedHashMap<String, Map<String, Integer>>();
        // #region factors
        results.put("그대로", repeat(i -> List.of()));
        results.put("순서만", repeat(i -> List.of(ORDER + "Random",
                "junit.jupiter.execution.order.random.seed=" + i)));
        results.put("시각만", repeat(i -> List.of("-Dnow=2026-03-10T23:30:00Z")));
        results.put("시드만", repeat(i -> List.of("-Dseed=" + (i + 3))));
        results.put("병렬만", repeat(i -> List.of(
                "junit.jupiter.execution.parallel.enabled=true",
                "junit.jupiter.execution.parallel.mode.classes.default=concurrent")));
        results.put("CPU만", busy(() -> repeat(i -> List.of())));
        // #endregion
        var tests = new TreeSet<String>();
        results.values().forEach(m -> tests.addAll(m.keySet()));
        System.out.println("테스트마다 10번 가운데 실패한 횟수: " + String.join(", ", results.keySet()));
        for (String t : tests) System.out.printf("%s: %s%n", t, results.values().stream().map(m -> String.valueOf(m.getOrDefault(t, 0))).collect(Collectors.joining(", ")));
    }

    interface Args { List<String> at(int i); }
    interface Run { Map<String, Integer> go() throws Exception; }

    static Map<String, Integer> repeat(Args change) throws Exception {
        var failed = new TreeMap<String, Integer>();
        for (int i = 0; i < TIMES; i++) {
            var args = new ArrayList<>(change.at(i));
            if (args.stream().noneMatch(a -> a.startsWith(ORDER))) args.add(ORDER + "MethodName");
            var c = new ArrayList<>(List.of("java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
            args.stream().filter(a -> a.startsWith("-D")).forEach(c::add);
            c.addAll(List.of("study.tool.Show", "quality.ch35." + which + "Tests", "quality.ch35." + which.split("\\.")[0] + ".BNeighborTests"));
            args.stream().filter(a -> !a.startsWith("-D")).forEach(c::add);
            var p = new ProcessBuilder(c).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(l -> l.startsWith("✓ ") || l.startsWith("✕ "))
                    .forEach(l -> failed.merge(l.substring(2), l.startsWith("✕") ? 1 : 0, Integer::sum));
            p.waitFor();
        }
        return failed;
    }
    static Map<String, Integer> busy(Run run) throws Exception {
        var stop = new AtomicBoolean();
        var burners = IntStream.range(0, Runtime.getRuntime().availableProcessors() * 8).mapToObj(i -> new Thread(() -> { double x = 1; while (!stop.get()) x = Math.sin(x) + 1; })).peek(Thread::start).toList();
        try { return run.go(); } finally { stop.set(true); for (Thread t : burners) t.join(); }
    }
}

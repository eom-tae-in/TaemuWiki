package gate;

import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** 추적표를 읽어 빈 곳, 없는 테스트, 겹친 줄을 찾아요. 표가 맞는지만 보고 테스트를 돌리지는 않아요. */
public class TraceCheck {
    record Line(String need, String scenario, String scope, String test) {}

    public static void main(String[] args) throws Exception {
        var needs = rows(args[0]); var lines = rows(args[1]).stream().map(r -> new Line(r[0], r[1], r[2], r[3])).toList();
        var tests = classes(Path.of(args[2]));
        var found = check(needs, lines, tests);
        found.forEach(f -> System.out.println("- " + f));
        System.out.println("요구 " + needs.size() + "개, 줄 " + lines.size() + "개, 살펴볼 곳 " + found.size() + "개");
        System.exit(found.isEmpty() ? 0 : 1);
    }

    // #region check
    static List<String> check(List<String[]> needs, List<Line> lines,
                              Set<String> tests) {
        var found = new ArrayList<String>();
        for (String[] n : needs)
            if (lines.stream().noneMatch(l -> l.need().equals(n[0])))
                found.add("시험이 없는 요구: " + n[0] + " " + n[1]
                        + " (위험 " + n[2] + ")");
        for (Line l : lines)
            if (!tests.contains(l.test()))
                found.add("없는 테스트: " + l.need() + "의 " + l.test());
        lines.stream().collect(Collectors.groupingBy(
                l -> l.need() + " " + l.scenario() + ", " + l.scope(),
                TreeMap::new, Collectors.counting()))
            .forEach((same, n) -> {
                if (n > 1) found.add("같은 범위에서 " + n + "번: " + same);
            });
        return found;
    }
    // #endregion

    static List<String[]> rows(String file) throws Exception { return Files.readAllLines(Path.of(file)).stream().filter(l -> !l.isBlank() && !l.startsWith("#")).map(l -> l.split(",")).toList(); }
    /** 실습 폴더의 자바 파일을 "묶음.이름"으로 모아요. 폴더 대신 이름을 적은 파일을 줘도 돼요. */
    static Set<String> classes(Path lab) throws Exception {
        if (Files.isRegularFile(lab)) return Set.copyOf(Files.readAllLines(lab));
        try (var files = Files.walk(lab)) {
            return files.filter(f -> f.toString().endsWith(".java")).map(f -> f.toString().replaceAll(".*/java/", "").replace(".java", "").replace('/', '.')).collect(Collectors.toSet());
        }
    }
}

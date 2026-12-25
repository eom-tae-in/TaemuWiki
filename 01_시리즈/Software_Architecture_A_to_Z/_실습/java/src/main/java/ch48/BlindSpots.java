package ch48;

import static kit.Kit.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.ToolProvider;

/** 기준 코드에 나쁜 클래스를 하나씩 더해 보고, 어느 검사가 알아차리는지 봐요. 기준 코드는 고치지 않아요. */
public class BlindSpots {
    record Bad(String name, String file, String code) { }
    static final List<Bad> ALL = List.of(
            new Bad("보상이 대여의 속 타입을 씀", "ride/rewards/Leak", "package ride.rewards; class Leak { ride.rental.domain.Rental other; }"),
            new Bad("규칙 안에 JDBC", "ride/rental/domain/Leak", "package ride.rental.domain; class Leak { org.springframework.jdbc.core.JdbcTemplate db; }"),
            new Bad("보상이 공개된 반납 명령을 부름", "ride/rewards/Leak", "package ride.rewards; class Leak { void x(ride.rental.ReturnBike r) { r.close(\"A\", \"R1\", \"E9\", java.time.Instant.EPOCH); } }"),
            new Bad("보상이 클래스 이름으로 찾아 씀", "ride/rewards/Leak", "package ride.rewards; class Leak { Object x() throws Exception { return Class.forName(\"ride.rental.domain.Rental\"); } }"),
            new Bad("보상이 SQL로 대여의 표를 읽음", "ride/rewards/adapter/Leak", "package ride.rewards.adapter; class Leak { String q = \"SELECT * FROM rental WHERE tenant = ?\"; }"),
            new Bad("표 이름을 이어 붙여 읽음", "ride/rewards/adapter/Leak", "package ride.rewards.adapter; class Leak { String q(String t) { return \"SELECT * FROM \" + t; } String x() { return q(\"ren\" + new StringBuilder(\"lat\").reverse()); } }"));

    static List<String> check(String path) throws Exception {
        var p = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Dstdout.encoding=UTF-8", "-cp", path, Rules.class.getName()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try (var r = p.inputReader(java.nio.charset.StandardCharsets.UTF_8)) { var out = r.lines().toList(); if (p.waitFor() != 0) throw new IllegalStateException("검사가 돌지 않았어요"); return out; }
    }
    static final int[] W = {34, 18, 14, 14};
    static void line(String name, List<String> hit, List<String> sql) {
        var old = hit.stream().filter(h -> !h.startsWith("+")).toList(); var added = new ArrayList<>(hit.stream().filter(h -> h.startsWith("+")).map(h -> h.substring(1) + " 목록").toList());
        row(W, name, old.isEmpty() ? "모름" : "걸림(" + String.join(",", old) + ")", added.isEmpty() ? "모름" : "걸림", sql.isEmpty() ? "모름" : "걸림");
    }
    public static void main(String[] args) throws Exception {
        String path = System.getProperty("java.class.path"); var owner = TableOwners.owners(Path.of("lab09/src/main/resources"));
        row(W, "더한 나쁜 코드", "처음 네 규칙", "더한 두 규칙", "SQL 글자 검사"); var clean = check(path); row(W, "없음(기준 코드)", clean.isEmpty() ? "통과" : "걸림", clean.isEmpty() ? "통과" : "걸림", TableOwners.strangers(Path.of("lab09/src/main/java/ride"), owner).isEmpty() ? "통과" : "걸림");
        for (var bad : ALL) {
            var dir = Files.createTempDirectory("bad"); var file = dir.resolve("src").resolve(bad.file() + ".java"); Files.createDirectories(file.getParent()); Files.writeString(file, bad.code()); var out = Files.createDirectories(dir.resolve("out"));
            int built = ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-cp", path, "-d", out.toString(), file.toString()); if (built != 0) throw new IllegalStateException("컴파일되지 않았어요: " + bad.name());
            line(bad.name(), check(out + File.pathSeparator + path), TableOwners.strangers(dir.resolve("src/ride"), owner));
            try (var all = Files.walk(dir)) { all.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
        say("\n여섯 가지 모두 컴파일은 됐어요.");
    }
}

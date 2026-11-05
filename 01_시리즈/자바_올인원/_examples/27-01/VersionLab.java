import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.classfile.ClassFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 27-01 버전 연대기와 버전 번호 읽는 법 — ① 출시일로 본 두 시대(기능 기다리기 vs 6개월 기차), ② LTS 간격,
 * ③ 지금 JVM의 버전 문자열 해부(Runtime.Version), ④ 옛 형식 "1.8.0_402"와 문자열 비교의 함정,
 * ⑤ javac --release가 받는 범위와 클래스 파일 버전(= 자바 버전 + 44), ⑥ JDK 21·25의 java -version. 파일은 work/에만 두고 지워요.
 */
public class VersionLab {
    static final Path W = Path.of("work");

    // 정식 출시(GA) 날짜 — OpenJDK·Oracle 발표 기준
    static final List<Object[]> RELEASES = List.of(
            new Object[] {"1.0", "1996-01-23"}, new Object[] {"1.1", "1997-02-19"}, new Object[] {"1.2", "1998-12-08"},
            new Object[] {"1.3", "2000-05-08"}, new Object[] {"1.4", "2002-02-06"}, new Object[] {"5", "2004-09-30"},
            new Object[] {"6", "2006-12-11"}, new Object[] {"7", "2011-07-28"}, new Object[] {"8", "2014-03-18"},
            new Object[] {"9", "2017-09-21"}, new Object[] {"10", "2018-03-20"}, new Object[] {"11", "2018-09-25"},
            new Object[] {"12", "2019-03-19"}, new Object[] {"13", "2019-09-17"}, new Object[] {"14", "2020-03-17"},
            new Object[] {"15", "2020-09-15"}, new Object[] {"16", "2021-03-16"}, new Object[] {"17", "2021-09-14"},
            new Object[] {"18", "2022-03-22"}, new Object[] {"19", "2022-09-20"}, new Object[] {"20", "2023-03-21"},
            new Object[] {"21", "2023-09-19"}, new Object[] {"22", "2024-03-19"}, new Object[] {"23", "2024-09-17"},
            new Object[] {"24", "2025-03-18"}, new Object[] {"25", "2025-09-16"}, new Object[] {"26", "2026-03-17"},
            new Object[] {"27", "2026-09-15"});
    static final List<String> LTS = List.of("8", "11", "17", "21", "25");

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            cadence();
            parseCurrent();
            oldFormat();
            releases();
            javaVersionOutputs();
        } finally {
            clean();
        }
    }

    // ---------- ①② 출시 간격 ----------

    static void cadence() {
        System.out.println("① 출시 간격 — 1.0(1996)부터 27(2026)까지 " + RELEASES.size() + "번");
        List<String> before = new ArrayList<>(), after = new ArrayList<>();
        long sumBefore = 0, sumAfter = 0;
        int nBefore = 0, nAfter = 0;
        long maxGap = 0;
        String maxPair = "";
        for (int i = 1; i < RELEASES.size(); i++) {
            String v = (String) RELEASES.get(i)[0], prev = (String) RELEASES.get(i - 1)[0];
            LocalDate d = LocalDate.parse((String) RELEASES.get(i)[1]), p = LocalDate.parse((String) RELEASES.get(i - 1)[1]);
            long days = ChronoUnit.DAYS.between(p, d);
            int feature = v.startsWith("1.") ? 1 : Integer.parseInt(v);
            if (feature <= 9) { sumBefore += days; nBefore++; before.add(prev + "→" + v + " " + months(days)); }
            else { sumAfter += days; nAfter++; after.add(v + ":" + d.getMonth().getValue() + "월"); }
            if (days > maxGap) { maxGap = days; maxPair = prev + "→" + v; }
        }
        System.out.println("  9까지(기능이 준비되면 출시): " + before);
        System.out.printf("    평균 간격 %.1f개월, 가장 긴 간격 %s %s%n", sumBefore / (double) nBefore / 30.44, maxPair, months(maxGap));
        System.out.println("  10부터(6개월마다 출시): 출시 달 " + after.stream().map(s -> s.substring(s.indexOf(':') + 1)).distinct().toList()
                + ", 평균 간격 " + String.format("%.1f", sumAfter / (double) nAfter / 30.44) + "개월, " + nAfter + "번 모두 3월 또는 9월");
        List<String> ltsGaps = new ArrayList<>();
        for (int i = 1; i < LTS.size(); i++) {
            LocalDate a = date(LTS.get(i - 1)), b = date(LTS.get(i));
            ltsGaps.add(LTS.get(i - 1) + "→" + LTS.get(i) + " " + Math.round(ChronoUnit.DAYS.between(a, b) / 365.25 * 10) / 10.0 + "년");
        }
        System.out.println("② LTS " + LTS + " — 간격 " + ltsGaps + " | 다음 LTS 29는 2027-09 예정(2년 주기)");
        long since = ChronoUnit.DAYS.between(date("25"), LocalDate.of(2026, 10, 30));
        System.out.println("  2026-10-30 기준: 최신 출시 27, 최신 LTS 25(출시 " + since + "일째)");
        System.out.println();
    }

    static LocalDate date(String v) {
        return RELEASES.stream().filter(r -> r[0].equals(v)).map(r -> LocalDate.parse((String) r[1])).findFirst().orElseThrow();
    }

    static String months(long days) {
        return String.format("%.0f개월", days / 30.44);
    }

    // ---------- ③ 지금 JVM의 버전 ----------

    static void parseCurrent() {
        Runtime.Version v = Runtime.version();
        System.out.println("③ 지금 JVM — java.runtime.version = " + System.getProperty("java.runtime.version"));
        System.out.println("  feature " + v.feature() + " · interim " + v.interim() + " · update " + v.update() + " · patch " + v.patch()
                + " | build " + v.build().map(String::valueOf).orElse("-") + " | optional " + v.optional().orElse("-") + " | pre " + v.pre().orElse("-"));
        for (String key : List.of("java.version", "java.specification.version", "java.vm.version", "java.class.version", "java.vendor")) {
            System.out.println("  " + key + " = " + System.getProperty(key));
        }
        System.out.println();
    }

    // ---------- ④ 옛 형식과 문자열 비교의 함정 ----------

    static void oldFormat() {
        System.out.println("④ 버전 문자열 다루기");
        for (String s : List.of("1.8.0_402", "11.0.22+7", "17.0.10", "21", "25.0.4.1+1-1-24.04.4-Ubuntu", "26-ea+12")) {
            try {
                Runtime.Version v = Runtime.Version.parse(s);
                System.out.println("  parse(\"" + s + "\") → feature " + v.feature() + ", 버전 숫자 " + v.version() + (v.pre().isPresent() ? ", 미리보기(pre) " + v.pre().get() : ""));
            } catch (IllegalArgumentException e) {
                System.out.println("  parse(\"" + s + "\") → IllegalArgumentException(옛 1.x 형식은 새 규칙에 안 맞아요)");
            }
        }
        List<String> names = new ArrayList<>(List.of("9", "11", "8", "17.0.2", "17.0.10"));
        names.sort(null);
        List<String> byVersion = new ArrayList<>(names);
        byVersion.sort(Comparator.comparing(Runtime.Version::parse));
        System.out.println("  문자열로 정렬 " + names + " vs Runtime.Version으로 정렬 " + byVersion);
        System.out.println();
    }

    // ---------- ⑤ --release 범위와 클래스 파일 버전 ----------

    static void releases() throws IOException {
        System.out.println("⑤ 이 javac(JDK " + Runtime.version().feature() + ")가 받는 --release와 클래스 파일 주 버전");
        Path src = W.resolve("src/A.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, "public class A { }");
        ToolProvider javac = ToolProvider.findFirst("javac").orElseThrow();
        List<String> ok = new ArrayList<>(), no = new ArrayList<>();
        StringBuilder majors = new StringBuilder();
        for (int r = 6; r <= Runtime.version().feature(); r++) {
            Path out = W.resolve("out" + r);
            StringWriter err = new StringWriter();
            int rc = javac.run(new PrintWriter(new StringWriter()), new PrintWriter(err), "--release", String.valueOf(r), "-d", out.toString(), src.toString());
            if (rc != 0) { no.add(String.valueOf(r)); continue; }
            ok.add(String.valueOf(r));
            int major = ClassFile.of().parse(Files.readAllBytes(out.resolve("A.class"))).majorVersion();
            if (r == 8 || r == 11 || r == 17 || r == 21 || r == 25) majors.append(r).append("→").append(major).append(' ');
        }
        System.out.println("  받음 " + ok.getFirst() + "~" + ok.getLast() + " | 거절 " + no + " | 주 버전 " + majors.toString().strip()
                + " | ClassFile.latestMajorVersion() = " + ClassFile.latestMajorVersion());
        System.out.println();
    }

    // ---------- ⑥ java -version ----------

    static void javaVersionOutputs() throws Exception {
        System.out.println("⑥ java -version 출력(표준 오류로 나와요)");
        String me = ProcessHandle.current().info().command().orElseThrow();
        for (String java : List.of("/usr/lib/jvm/java-21-openjdk-amd64/bin/java", me)) {
            if (!Files.exists(Path.of(java))) continue;
            ProcessBuilder pb = new ProcessBuilder(java, "-version").redirectErrorStream(true);
            pb.environment().remove("JAVA_TOOL_OPTIONS");
            Process p = pb.start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            p.waitFor();
            out.lines().forEach(l -> System.out.println("  " + l));
        }
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}

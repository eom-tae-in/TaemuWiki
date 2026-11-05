import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.reflect.ClassFileFormatVersion;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 99-04 클래스 파일 버전 번호 표 실습.
 * 실행: java -Dstdout.encoding=UTF-8 VersionLab.java   (약 15초, ☕24+, work/는 끝나면 지워요)
 * JDK 21이 /usr/lib/jvm/java-21-openjdk-amd64에 있으면 같은 클래스 파일을 21에서도 읽어 봐요(없으면 건너뛰어요).
 */
public class VersionLab {
    static final Path WORK = Path.of("work");
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static final Path JDK21 = Path.of("/usr/lib/jvm/java-21-openjdk-amd64/bin/java");

    public static void main(String[] args) throws Exception {
        deleteWork();
        Files.createDirectories(WORK);
        try {
            enumTable();
            javacRelease();
            loading();
        } finally {
            deleteWork();
        }
    }

    // ───────────── ① JDK가 아는 버전 목록 ─────────────
    static void enumTable() {
        ClassFileFormatVersion[] all = ClassFileFormatVersion.values();
        System.out.printf("① java.lang.reflect.ClassFileFormatVersion(☕20+): %d개, latest() = %s(주 버전 %d) · ClassFile.latestMajorVersion() = %d%n",
                all.length, ClassFileFormatVersion.latest(), ClassFileFormatVersion.latest().major(), ClassFile.latestMajorVersion());
        StringBuilder sb = new StringBuilder("  ");
        for (ClassFileFormatVersion v : all) {
            sb.append(v.name().replace("RELEASE_", "")).append("→").append(v.major()).append(' ');
            if (sb.length() > 100) { System.out.println(sb); sb = new StringBuilder("  "); }
        }
        if (sb.length() > 2) System.out.println(sb);
        System.out.printf("  규칙 확인: 주 버전 − 44 = 기능 버전(9 이상) → %s · RELEASE_0과 RELEASE_1은 둘 다 %d · fromMajor(52) = %s%n",
                Stream.of(all).filter(v -> v.ordinal() >= 9).allMatch(v -> v.major() - 44 == v.ordinal()) ? "모두 맞음" : "어긋남",
                ClassFileFormatVersion.RELEASE_1.major(), ClassFileFormatVersion.fromMajor(52));
    }

    // ───────────── ② javac --release N이 만드는 주 버전 ─────────────
    static void javacRelease() throws IOException {
        System.out.println("② JDK 25 javac --release N이 만드는 클래스 파일의 주 버전");
        Path src = WORK.resolve("R.java");
        Files.writeString(src, "public class R { public static int v() { return 1; } }");
        StringBuilder ok = new StringBuilder("  ");
        List<String> rejected = new ArrayList<>();
        for (int n = 5; n <= 26; n++) {
            Path out = WORK.resolve("rel" + n);
            Files.createDirectories(out);
            StringWriter sw = new StringWriter();
            int rc = java.util.spi.ToolProvider.findFirst("javac").orElseThrow()
                    .run(new PrintWriter(sw), new PrintWriter(sw), "--release", String.valueOf(n), "-d", out.toString(), src.toString());
            if (rc != 0) {
                String msg = sw.toString().lines().filter(l -> l.startsWith("error:")).findFirst().orElse("오류").replace("error: ", "");
                rejected.add(n + "(" + msg + ")");
                continue;
            }
            byte[] b = Files.readAllBytes(out.resolve("R.class"));
            int minor = ((b[4] & 0xFF) << 8) | (b[5] & 0xFF), major = ((b[6] & 0xFF) << 8) | (b[7] & 0xFF);
            ok.append(String.format("%d→%d.%d ", n, major, minor));
            if (ok.length() > 100) { System.out.println(ok); ok = new StringBuilder("  "); }
        }
        if (ok.length() > 2) System.out.println(ok);
        System.out.println("  받지 않은 값: " + String.join(" · ", rejected));
        // 경고가 붙는 오래된 대상
        StringWriter sw = new StringWriter();
        java.util.spi.ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(sw), new PrintWriter(sw), "--release", "8", "-d", WORK.resolve("rel8w").toString(), src.toString());
        System.out.println("  --release 8의 경고: " + sw.toString().lines().filter(l -> l.startsWith("warning")).collect(Collectors.joining(" / ")));
    }

    // ───────────── ③ 주 버전만 다른 클래스 파일을 JVM에 읽혀 보기 ─────────────
    static void loading() throws Exception {
        System.out.println("③ 주 버전만 다른 클래스 파일(메서드 하나: return 7)을 만들어 JVM에 읽혀 보기 — 자식 JVM");
        Path dir = WORK.resolve("classes");
        Files.createDirectories(dir);
        List<String> names = new ArrayList<>();
        for (int major = 45; major <= 72; major++) names.add(make(dir, "V" + major, major, 0));
        names.add(make(dir, "V69p", 69, 0xFFFF));            // 미리보기 표시
        names.add(make(dir, "V65p", 65, 0xFFFF));
        names.add(make(dir, "V45m3", 45, 3));                // 1.0.2·1.1 시절의 45.3
        Path loader = WORK.resolve("Load.java");
        Files.writeString(loader, """
                import java.nio.file.*;
                public class Load extends ClassLoader {
                    public static void main(String[] a) throws Exception {
                        StringBuilder ok = new StringBuilder(), bad = new StringBuilder();
                        for (int i = 1; i < a.length; i++) {
                            byte[] b = Files.readAllBytes(Path.of(a[0], a[i] + ".class"));
                            try {
                                Class<?> c = new Load().defineClass(a[i], b, 0, b.length);
                                Object r = c.getMethod("v").invoke(null);
                                ok.append(a[i]).append(' ');
                            } catch (Throwable t) {
                                bad.append(a[i]).append('(').append(t.getClass().getSimpleName()).append(") ");
                            }
                        }
                        System.out.println("OK: " + ok.toString().strip());
                        System.out.println("거부: " + bad.toString().strip());
                    }
                }
                """);
        StringWriter sw = new StringWriter();
        int rc = java.util.spi.ToolProvider.findFirst("javac").orElseThrow()
                .run(new PrintWriter(sw), new PrintWriter(sw), "--release", "21", "-d", WORK.toString(), loader.toString());
        if (rc != 0) throw new IllegalStateException(sw.toString());
        List<String> jvms = new ArrayList<>(List.of(JAVA));
        if (Files.isExecutable(JDK21)) jvms.add(JDK21.toString());
        for (String jvm : jvms) for (boolean preview : new boolean[]{false, true}) {
            List<String> cmd = new ArrayList<>(List.of(jvm, "-Dstdout.encoding=UTF-8"));
            if (preview) cmd.add("--enable-preview");
            cmd.addAll(List.of("-cp", WORK.toString(), "Load", dir.toString()));
            cmd.addAll(names);
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
            pb.environment().remove("JAVA_TOOL_OPTIONS");
            Process p = pb.start();
            List<String> out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
            p.waitFor();
            String ver = jvm.equals(JAVA) ? System.getProperty("java.version") : "21";
            System.out.println("  JDK " + ver + (preview ? " --enable-preview" : "") + ":");
            for (String l : out) System.out.println("    " + compress(l));
        }
    }

    /** "V45 V46 … V69" 같은 연속 구간을 "V45~V69"로 줄여 보여 줘요 */
    static String compress(String line) {
        String[] head = line.split(": ", 2);
        if (head.length < 2 || head[1].isBlank()) return line;
        List<String> parts = new ArrayList<>(List.of(head[1].split(" ")));
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < parts.size()) {
            String p = parts.get(i);
            int n = num(p);
            int j = i;
            String suffix = p.replaceAll("^V\\d+", "");
            while (n >= 0 && j + 1 < parts.size() && num(parts.get(j + 1)) == num(parts.get(j)) + 1
                    && parts.get(j + 1).replaceAll("^V\\d+", "").equals(suffix)) j++;
            out.add(j > i + 1 ? "V" + n + "~V" + num(parts.get(j)) + suffix : String.join(" ", parts.subList(i, j + 1)));
            i = j + 1;
        }
        return head[0] + ": " + String.join(" ", out);
    }

    static int num(String p) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^V(\\d+)(\\(.*\\))?$").matcher(p);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    static String make(Path dir, String name, int major, int minor) throws IOException {
        byte[] b = ClassFile.of().build(ClassDesc.of(name), cb -> cb
                .withVersion(major, minor)
                .withMethodBody("v", MethodTypeDesc.of(ClassDesc.ofDescriptor("I")), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                        code -> code.bipush(7).ireturn()));
        Files.write(dir.resolve(name + ".class"), b);
        return name;
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}

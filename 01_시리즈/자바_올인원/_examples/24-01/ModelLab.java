import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 24-01 자바 보안 모델의 역사 — 실습
 *   ① JDK 21: Security Manager와 정책 파일로 '코드 출처별 권한' + 스택 검사 + doPrivileged (예전 모델이 실제로 어떻게 동작했나)
 *   ② JDK 25: Security Manager를 켜려 하면 / 관련 API가 지금 하는 일
 *   ③ JDK 25: 그 자리를 채우는 '기본으로 무결성' — 네이티브 접근·Unsafe·깊은 리플렉션 경고와 거부
 * 실행: java -Dstdout.encoding=UTF-8 ModelLab.java      (JDK 25로 실행, JDK 21이 /usr/lib/jvm/java-21-openjdk-amd64에 있어야 해요)
 */
public class ModelLab {
    static final String JDK21 = System.getProperty("jdk21", "/usr/lib/jvm/java-21-openjdk-amd64") + "/bin/java";
    static final String JDK25 = ProcessHandle.current().info().command().orElse("java");

    public static void main(String[] args) throws Exception {
        Path here = Path.of("").toAbsolutePath(), work = here.resolve("work");
        try {
            for (String part : List.of("app", "lib", "plugin")) Files.createDirectories(work.resolve(part));
            compile(work.resolve("lib"), null, here.resolve("sm/lib/TrustedLib.java"));
            compile(work.resolve("plugin"), work.resolve("lib"), here.resolve("sm/plugin/Plugin.java"));
            compile(work.resolve("app"), null, here.resolve("sm/app/Host.java"));
            Files.writeString(work.resolve("secret.txt"), "금고 비밀번호 0000\n");
            Files.writeString(work.resolve("app.policy"),
                    "grant codeBase \"" + work.resolve("app").toUri() + "\" { permission java.security.AllPermission; };\n"
                  + "grant codeBase \"" + work.resolve("lib").toUri() + "\" { permission java.io.FilePermission \"" + work.resolve("secret.txt") + "\", \"read\"; };\n");

            System.out.println("① JDK 21 + Security Manager + 정책 파일 (app/ 모든 권한, lib/ 비밀 파일 읽기만, plugin/ 권한 없음)");
            run(JDK21, "-Djava.security.manager", "-Djava.security.policy=" + work.resolve("app.policy"), "-cp", work.resolve("app").toString(), "Host", work.toString());
            System.out.println("  같은 프로그램을 Security Manager 없이:");
            run(JDK21, "-cp", work.resolve("app").toString(), "Host", work.toString());

            System.out.println("\n② JDK 25에서 Security Manager를 켜려 하면");
            run(JDK25, "-Djava.security.manager", "-cp", work.resolve("app").toString(), "Host", work.toString());
            run(JDK25, "-Djava.security.manager=allow", "-cp", work.resolve("app").toString(), "Host", work.toString());
            System.out.println("  JDK 25에서 관련 API를 부르면:");
            run(JDK25, src("sm"));

            System.out.println("\n③ JDK 25의 '기본으로 무결성' — 경고와 거부");
            System.out.println("  네이티브 함수 호출(FFM) — 옵션 없음 / --enable-native-access=ALL-UNNAMED / --illegal-native-access=deny");
            run(JDK25, src("ffm"));
            run(JDK25, "--enable-native-access=ALL-UNNAMED", src("ffm"));
            run(JDK25, "--illegal-native-access=deny", src("ffm"));
            System.out.println("  sun.misc.Unsafe 메모리 접근 — 옵션 없음 / --sun-misc-unsafe-memory-access=allow / =deny");
            run(JDK25, src("unsafe"));
            run(JDK25, "--sun-misc-unsafe-memory-access=allow", src("unsafe"));
            run(JDK25, "--sun-misc-unsafe-memory-access=deny", src("unsafe"));
            System.out.println("  JDK 내부 필드 열기(깊은 리플렉션)");
            run(JDK25, src("deep"));
        } finally {
            try (var s = Files.walk(work)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
    }

    static String src(String mode) { return Path.of("integrity/Integrity.java").toAbsolutePath() + "\u0000" + mode; }

    static void compile(Path out, Path cp, Path file) {
        List<String> a = new ArrayList<>(List.of("--release", "21", "-nowarn", "-Xlint:-removal", "-d", out.toString()));
        if (cp != null) a.addAll(List.of("-cp", cp.toString()));
        a.add(file.toString());
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, a.toArray(String[]::new)) != 0) throw new IllegalStateException("컴파일 실패 " + file);
    }

    static void run(String javaBin, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(javaBin, "-Dstdout.encoding=UTF-8"));
        for (String a : args) cmd.addAll(Arrays.asList(a.split("\u0000")));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        int code = p.waitFor();
        String opts = String.join(" ", cmd.subList(2, cmd.size())).replace(Path.of("").toAbsolutePath() + "/", "").replaceAll("\\S*/(work/)", "$1");
        System.out.println("  $ " + (javaBin.equals(JDK21) ? "java21 " : "java25 ") + opts + (code != 0 ? "   (종료 코드 " + code + ")" : ""));
        for (String line : out.split("\n")) if (!line.isBlank()) System.out.println("    " + line.replace(Path.of("").toAbsolutePath() + "/", ""));
    }
}

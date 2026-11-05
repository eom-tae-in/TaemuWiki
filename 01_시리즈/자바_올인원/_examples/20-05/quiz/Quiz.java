import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.spi.ToolProvider;

public class Quiz {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) {                                   // 자식 JVM에서 실행되는 부분
            System.out.println(java.nio.charset.Charset.isSupported("MS949") + " "
                    + ModuleLayer.boot().findModule("jdk.localedata").isPresent() + " "
                    + DayOfWeek.THURSDAY.getDisplayName(TextStyle.FULL, Locale.KOREAN));
            return;
        }
        Path rt = Files.createTempDirectory("rt").resolve("image");
        ToolProvider.findFirst("jlink").orElseThrow().run(System.out, System.err, "--add-modules", "java.base", "--output", rt.toString());
        String cp = System.getProperty("java.class.path");
        for (Path java : new Path[] { Path.of(System.getProperty("java.home"), "bin", "java"), rt.resolve("bin/java") }) {
            Process p = new ProcessBuilder(java.toString(), "-Dstdout.encoding=UTF-8", "-cp", cp, "Quiz", "child").redirectErrorStream(true).start();
            new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(l -> !l.startsWith("Picked up")).forEach(System.out::println);
            p.waitFor();
        }
        try (var files = Files.walk(rt.getParent())) {           // 임시 런타임 지우기
            files.sorted(java.util.Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
        }
    }
}

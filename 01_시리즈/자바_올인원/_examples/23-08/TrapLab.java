import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 23-08 DB 연동 실무 함정 — 실습 (같은 폴더의 Pg.java·TrapChild.java와 driver/를 함께 써요)
 *   ① 타임아웃(서버 statement_timeout·lock_timeout, JDBC setQueryTimeout, setNetworkTimeout)   ② idle in transaction
 *   ③ 시간대(TIMESTAMP와 JVM 기본 시간대, timestamptz와 세션 TimeZone)   ④ 숫자 정밀도   ⑤ 글자 수
 *   진짜 PostgreSQL 16 + 23-01의 미니 드라이버(질의 취소·소켓 시간 한도를 더함) + H2 2.2
 * 실행: java -cp <h2-2.2.220.jar> -Dstdout.encoding=UTF-8 TrapLab.java     (리눅스 root, PostgreSQL 16 서버 바이너리)
 */
public class TrapLab {
    public static void main(String[] args) throws Exception {
        Path here = Path.of("").toAbsolutePath(), work = here.resolve("work"), classes = work.resolve("classes");
        Files.createDirectories(classes.resolve("META-INF/services"));
        List<String> srcs = new ArrayList<>(List.of("-d", classes.toString()));
        try (var s = Files.list(here.resolve("driver/mini"))) { s.forEach(p -> srcs.add(p.toString())); }
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, srcs.toArray(String[]::new)) != 0) throw new IllegalStateException("드라이버 컴파일 실패");
        Files.copy(here.resolve("driver/META-INF/services/java.sql.Driver"), classes.resolve("META-INF/services/java.sql.Driver"), StandardCopyOption.REPLACE_EXISTING);
        Pg.start();
        try {
            ProcessBuilder pb = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-Dstdout.encoding=UTF-8",
                    "-cp", System.getProperty("java.class.path") + ":" + classes, here.resolve("TrapChild.java").toString()).redirectErrorStream(true);
            pb.environment().remove("JAVA_TOOL_OPTIONS");
            Process p = pb.start();
            System.out.print(new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            p.waitFor();
        } finally {
            Pg.stop();
            Pg.deleteTree(work);
        }
    }
}

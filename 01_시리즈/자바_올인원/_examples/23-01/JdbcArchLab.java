import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 23-01 JDBC 아키텍처 — 실습 (같은 폴더의 Pg.java·ArchChild.java와 driver/를 함께 써요)
 *   진짜 PostgreSQL 16을 띄우고, driver/의 미니 JDBC 드라이버(PostgreSQL 프로토콜 일부를 직접 구현)를 work/에 컴파일해
 *   H2 드라이버와 함께 클래스 경로에 올린 자식 JVM(ArchChild)에서 ①~⑤를 실행해요. 끝나면 PostgreSQL과 work/를 지워요.
 * 실행: java -cp <h2-2.2.220.jar> -Dstdout.encoding=UTF-8 JdbcArchLab.java     (리눅스 root, PostgreSQL 16 서버 바이너리)
 */
public class JdbcArchLab {
    public static void main(String[] args) throws Exception {
        Path here = Path.of("").toAbsolutePath(), work = here.resolve("work"), classes = work.resolve("classes");
        Files.createDirectories(classes.resolve("META-INF/services"));
        List<String> srcs = new ArrayList<>(List.of("-d", classes.toString()));
        try (var s = Files.list(here.resolve("driver/mini"))) { s.forEach(p -> srcs.add(p.toString())); }
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, srcs.toArray(String[]::new)) != 0) throw new IllegalStateException("드라이버 컴파일 실패");
        Files.copy(here.resolve("driver/META-INF/services/java.sql.Driver"), classes.resolve("META-INF/services/java.sql.Driver"), StandardCopyOption.REPLACE_EXISTING);
        Pg.start();
        try {
            String cp = System.getProperty("java.class.path") + ":" + classes;
            ProcessBuilder pb = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-Dstdout.encoding=UTF-8", "-cp", cp, here.resolve("ArchChild.java").toString())
                    .redirectErrorStream(true);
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

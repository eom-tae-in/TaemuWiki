import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 23-03 PreparedStatement와 SQL Injection — 실습 (같은 폴더의 Pg.java·PreparedChild.java와 driver/를 함께 써요)
 *   ① 로그인 확인: 이어 붙이기 vs PreparedStatement (H2 연습용 DB)   ② 선 위에서: 단순 질의(Q) vs Parse/Bind (진짜 PostgreSQL + 미니 드라이버)
 *   ③ 매개변수가 될 수 없는 것과 허용 목록, IN 목록   ④ LIKE의 와일드카드 이스케이프   ⑤ 준비된 문장 재사용의 속도
 * 실행: java -cp <h2-2.2.220.jar> -Dstdout.encoding=UTF-8 PreparedLab.java     (리눅스 root, PostgreSQL 16 서버 바이너리)
 */
public class PreparedLab {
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
                    "-cp", System.getProperty("java.class.path") + ":" + classes, here.resolve("PreparedChild.java").toString()).redirectErrorStream(true);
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

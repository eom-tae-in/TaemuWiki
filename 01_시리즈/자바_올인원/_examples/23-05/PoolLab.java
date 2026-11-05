import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 23-05 커넥션 풀 — 실습 (같은 폴더의 Pg.java·PoolChild.java, driver/, pool/을 함께 써요)
 *   ① 연결 하나의 값   ② 풀 고갈   ③ 누수   ④ 상태 오염   ⑤ 죽은 연결과 수명   ⑥ 풀 크기와 처리량   ⑦ 풀 교착
 *   진짜 PostgreSQL 16을 띄우고, 23-01의 미니 드라이버 + 직접 만든 MiniPool(HikariCP의 뼈대)로 실험해요.
 * 실행: java -Dstdout.encoding=UTF-8 PoolLab.java     (리눅스 root, PostgreSQL 16 서버 바이너리)
 */
public class PoolLab {
    public static void main(String[] args) throws Exception {
        Path here = Path.of("").toAbsolutePath(), work = here.resolve("work"), classes = work.resolve("classes");
        Files.createDirectories(classes.resolve("META-INF/services"));
        List<String> srcs = new ArrayList<>(List.of("-d", classes.toString()));
        for (String dir : List.of("driver/mini", "pool"))
            try (var s = Files.list(here.resolve(dir))) { s.forEach(p -> srcs.add(p.toString())); }
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, srcs.toArray(String[]::new)) != 0) throw new IllegalStateException("드라이버·풀 컴파일 실패");
        Files.copy(here.resolve("driver/META-INF/services/java.sql.Driver"), classes.resolve("META-INF/services/java.sql.Driver"), StandardCopyOption.REPLACE_EXISTING);
        Pg.start();
        try {
            ProcessBuilder pb = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-Dstdout.encoding=UTF-8",
                    "-cp", classes.toString(), here.resolve("PoolChild.java").toString()).redirectErrorStream(true);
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

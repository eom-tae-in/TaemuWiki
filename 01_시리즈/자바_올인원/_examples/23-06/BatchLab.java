import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 23-06 배치 처리와 대용량 데이터 — 실습 (같은 폴더의 Pg.java·BatchChild.java와 driver/를 함께 써요)
 *   ① 5,000행 넣기 다섯 가지(한 행씩·트랜잭션·배치·다중 행·COPY) × 같은 컴퓨터/왕복 1ms   ② 배치 중간 실패
 *   ③ 100만 행 읽기와 힙 64MB   ④ fetchSize와 왕복   ⑤ 포털이 트랜잭션 안에서만 살아 있는 이유
 *   진짜 PostgreSQL 16 + 23-01의 미니 드라이버(배치 파이프라이닝·포털·COPY를 더함) + H2 2.2
 * 실행: java -cp <h2-2.2.220.jar> -Dstdout.encoding=UTF-8 BatchLab.java     (리눅스 root, PostgreSQL 16 서버 바이너리)
 */
public class BatchLab {
    public static void main(String[] args) throws Exception {
        Path here = Path.of("").toAbsolutePath(), work = here.resolve("work"), classes = work.resolve("classes");
        Files.createDirectories(classes.resolve("META-INF/services"));
        List<String> srcs = new ArrayList<>(List.of("-d", classes.toString()));
        try (var s = Files.list(here.resolve("driver/mini"))) { s.forEach(p -> srcs.add(p.toString())); }
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, srcs.toArray(String[]::new)) != 0) throw new IllegalStateException("드라이버 컴파일 실패");
        Files.copy(here.resolve("driver/META-INF/services/java.sql.Driver"), classes.resolve("META-INF/services/java.sql.Driver"), StandardCopyOption.REPLACE_EXISTING);
        Pg.start();
        try {
            ProcessBuilder pb = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-Xmx64m", "-Dstdout.encoding=UTF-8",
                    "-cp", System.getProperty("java.class.path") + ":" + classes, here.resolve("BatchChild.java").toString()).redirectErrorStream(true);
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

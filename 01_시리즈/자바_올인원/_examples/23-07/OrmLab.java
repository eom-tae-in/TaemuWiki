import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 23-07 JDBC에서 ORM으로 — 실습 (같은 폴더의 Pg.java·OrmChild.java, driver/, lib/을 함께 써요)
 *   ① 같은 조회 네 가지(순수 JDBC·JdbcTemplate식·매퍼·ORM)   ② 예외 번역   ③ 매퍼의 #{}와 ${}
 *   ④ 영속성 컨텍스트(식별자 지도·변경 감지·쓰기 지연)   ⑤ N+1과 해결(배치 페치·join fetch)   ⑥ 세션 밖 지연 로딩
 *   lib/의 MiniJdbcTemplate·MiniMapper·Session은 스프링·MyBatis·Hibernate의 원리를 줄여 옮긴 실습용이에요.
 * 실행: java -cp <h2-2.2.220.jar> -Dstdout.encoding=UTF-8 OrmLab.java     (리눅스 root, PostgreSQL 16 서버 바이너리)
 */
public class OrmLab {
    public static void main(String[] args) throws Exception {
        Path here = Path.of("").toAbsolutePath(), work = here.resolve("work"), classes = work.resolve("classes");
        Files.createDirectories(classes.resolve("META-INF/services"));
        List<String> srcs = new ArrayList<>(List.of("-d", classes.toString()));
        for (String dir : List.of("driver/mini", "lib/jdbc", "lib/mapper", "lib/orm", "lib/model"))
            try (var s = Files.list(here.resolve(dir))) { s.forEach(p -> srcs.add(p.toString())); }
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, srcs.toArray(String[]::new)) != 0) throw new IllegalStateException("컴파일 실패");
        Files.copy(here.resolve("driver/META-INF/services/java.sql.Driver"), classes.resolve("META-INF/services/java.sql.Driver"), StandardCopyOption.REPLACE_EXISTING);
        Pg.start();
        try {
            ProcessBuilder pb = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-Dstdout.encoding=UTF-8",
                    "-cp", System.getProperty("java.class.path") + ":" + classes, here.resolve("OrmChild.java").toString()).redirectErrorStream(true);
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

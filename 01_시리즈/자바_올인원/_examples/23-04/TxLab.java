import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 23-04 트랜잭션과 격리 수준 — 실습 (같은 폴더의 Pg.java·TxChild.java와 driver/를 함께 써요)
 *   ① 원자성과 세이브포인트   ② 더티 리드   ③ 반복 불가능한 읽기   ④ 팬텀   ⑤ 갱신 손실과 해결   ⑥ 쓰기 왜곡   ⑦ 실패한 문장 뒤의 트랜잭션
 *   ②~⑦은 같은 시나리오를 H2 2.2와 진짜 PostgreSQL 16(23-01의 미니 드라이버)에서 나란히 돌려요.
 * 실행: java -cp <h2-2.2.220.jar> -Dstdout.encoding=UTF-8 TxLab.java     (리눅스 root, PostgreSQL 16 서버 바이너리)
 */
public class TxLab {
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
                    "-cp", System.getProperty("java.class.path") + ":" + classes, here.resolve("TxChild.java").toString()).redirectErrorStream(true);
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

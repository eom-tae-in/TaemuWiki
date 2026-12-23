package shop;

import org.junit.platform.engine.*;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.*;
import java.util.*;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

// 진짜 Testcontainers로 21-07의 5절을 확인 (Docker 필요)
public class TestcontainersLab {
    static String sh(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String s = new String(p.getInputStream().readAllBytes()); p.waitFor(); return s.strip();
    }
    static long ms(long t) { return (System.nanoTime() - t) / 1_000_000; }
    static String rows(PostgreSQLContainer pg, String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword()); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            List<String> l = new ArrayList<>(); while (r.next()) l.add(r.getString(1)); return String.join(",", l);
        }
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(); return; }
        System.out.println("⑤ 띄우고, 포트를 알아내고, 지우기");
        long t = System.nanoTime();
        PostgreSQLContainer one = new PostgreSQLContainer("postgres:16"); one.start();
        System.out.println("   첫 컨테이너 " + ms(t) + " ms (Docker 연결 + Ryuk 포함)");
        t = System.nanoTime();
        PostgreSQLContainer two = new PostgreSQLContainer("postgres:16"); two.start();
        System.out.println("   둘째 컨테이너 " + ms(t) + " ms");
        System.out.println("   컨테이너 안 포트 5432 → 호스트 포트 " + one.getMappedPort(5432) + ", " + two.getMappedPort(5432));
        System.out.println("   " + one.getJdbcUrl());
        System.out.println("   떠 있는 이미지: " + new TreeSet<>(List.of(sh("docker", "ps", "--format", "{{.Image}}").split("\n"))));
        t = System.nanoTime(); two.stop(); System.out.println("   stop() " + ms(t) + " ms");

        System.out.println("\n⑥ 태그만 다른 두 이미지: 문자 정렬 b,B,a,A,나,가");
        PostgreSQLContainer alpine = new PostgreSQLContainer("postgres:16-alpine"); alpine.start();
        for (var e : Map.of("postgres:16", one, "postgres:16-alpine", alpine).entrySet().stream().sorted(Map.Entry.comparingByKey()).toList())
            System.out.printf("   %-20s %-22s datcollate=%s, %s%n", e.getKey(), rows(e.getValue(), "SELECT x FROM (VALUES ('b'),('B'),('a'),('A'),('나'),('가')) t(x) ORDER BY x"),
                    rows(e.getValue(), "SELECT datcollate FROM pg_database WHERE datname = current_database()"), rows(e.getValue(), "SHOW server_version"));
        for (var pg : List.of(one, alpine))
            System.out.println("   COLLATE \"en-US-x-icu\" 명시: " + rows(pg, "SELECT x FROM (VALUES ('b'),('B'),('a'),('A'),('나'),('가')) t(x) ORDER BY x COLLATE \"en-US-x-icu\""));
        one.stop(); alpine.stop();

        System.out.println("\n⑦ JUnit 확장: static 필드(공유) vs 인스턴스 필드(테스트마다)");
        for (Class<?> k : List.of(OrderRepositoryIT.class, PerTestIT.class)) {
            System.out.println("   " + k.getSimpleName());
            t = System.nanoTime(); int[] n = new int[2];
            LauncherFactory.create().execute(LauncherDiscoveryRequestBuilder.request().selectors(selectClass(k)).build(), new TestExecutionListener() {
                @Override public void executionFinished(TestIdentifier id, TestExecutionResult r) {
                    if (id.isTest()) { n[r.getStatus() == TestExecutionResult.Status.SUCCESSFUL ? 0 : 1]++; r.getThrowable().ifPresent(e -> System.out.println("      " + id.getDisplayName() + " " + e)); }
                }
            });
            System.out.println("   → 성공 " + n[0] + ", 실패 " + n[1] + ", " + ms(t) + " ms");
        }

        System.out.println("\n⑧ 테스트 JVM이 갑자기 죽으면 (Runtime.halt)");
        for (String off : List.of("false", "true")) {
            ProcessBuilder pb = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "shop.TestcontainersLab", "child");
            pb.environment().put("TESTCONTAINERS_RYUK_DISABLED", off);
            Process p = pb.redirectError(ProcessBuilder.Redirect.DISCARD).start();
            String id = new String(p.getInputStream().readAllBytes()).strip(); p.waitFor(); t = System.nanoTime();
            String alive; do { Thread.sleep(500); alive = sh("docker", "ps", "-q", "--no-trunc", "--filter", "id=" + id); } while (!alive.isEmpty() && ms(t) < 20_000);
            System.out.println("   Ryuk " + (off.equals("true") ? "끔" : "켬") + ": " + (alive.isEmpty() ? "약 " + Math.round(ms(t) / 1000.0) + "초 뒤 컨테이너가 사라짐" : "20초가 지나도 컨테이너가 남아 있음 → docker rm -f로 직접 지움"));
            if (!alive.isEmpty()) sh("docker", "rm", "-f", id);
        }
    }
    static void child() { PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16"); pg.start(); System.out.println(pg.getContainerId()); System.out.flush(); Runtime.getRuntime().halt(1); }
}

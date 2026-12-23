import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 도커로 PostgreSQL 16을 띄웠다가 끝나면 지워요. 데이터도 함께 사라져요. */
final class PgDocker implements AutoCloseable {
    static final String NAME = "pg-lab", URL = "jdbc:postgresql://localhost:54330/test", USER = "test", PASSWORD = "lab";

    static PgDocker start() throws Exception {
        docker("rm", "-f", NAME);
        docker("run", "-d", "--name", NAME, "-e", "POSTGRES_USER=" + USER, "-e", "POSTGRES_PASSWORD=" + PASSWORD, "-p", "54330:5432", "postgres:16");
        for (int i = 0; i < 100; i++) {
            Thread.sleep(200);
            try (Connection c = connect()) { return new PgDocker(); } catch (SQLException e) { /* 아직 뜨는 중 */ }
        }
        throw new IllegalStateException("PostgreSQL이 뜨지 않았어요: " + docker("logs", NAME));
    }

    static Connection connect() throws SQLException { return DriverManager.getConnection(URL, USER, PASSWORD); }

    @Override public void close() throws Exception { docker("rm", "-f", NAME); }

    static String docker(String... a) throws Exception {
        List<String> cmd = new ArrayList<>(List.of("docker"));
        cmd.addAll(List.of(a));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out;
    }
}

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** 실습용 PostgreSQL 16을 /tmp/pg23lab에 만들고 127.0.0.1:54329에서 띄웠다가 지워요(리눅스 root, postgres 사용자와 서버 바이너리 필요). */
public final class Pg {
    static final Path BIN = Path.of(System.getProperty("pgbin", "/usr/lib/postgresql/16/bin"));
    static final Path DIR = Path.of("/tmp/pg23lab");
    static final int PORT = 54329;
    private Pg() { }

    static void start() throws Exception {
        stopQuietly();
        deleteTree(DIR);
        Files.createDirectories(DIR);
        exec("chown", "postgres:postgres", DIR.toString());
        exec("runuser", "-u", "postgres", "--", BIN.resolve("initdb").toString(), "-D", DIR.resolve("data").toString(), "-U", "test", "--auth=trust",
                "--locale-provider=icu", "--icu-locale=en-US", "--locale=C.UTF-8", "-E", "UTF8");
        exec("runuser", "-u", "postgres", "--", BIN.resolve("pg_ctl").toString(), "-D", DIR.resolve("data").toString(),
                "-o", "-p " + PORT + " -k " + DIR + " -c listen_addresses=127.0.0.1 -c max_connections=200", "-l", DIR.resolve("log").toString(), "-w", "start");
    }

    static void stop() throws Exception {
        exec("runuser", "-u", "postgres", "--", BIN.resolve("pg_ctl").toString(), "-D", DIR.resolve("data").toString(), "-m", "fast", "-w", "stop");
        deleteTree(DIR);
    }

    static void stopQuietly() { try { if (Files.exists(DIR.resolve("data/postmaster.pid"))) stop(); } catch (Exception ignored) { } }

    static String exec(String... cmd) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes());
        if (p.waitFor() != 0) throw new IOException(String.join(" ", cmd) + " 실패:\n" + out);
        return out;
    }

    static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var s = Files.walk(root)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
    }
}

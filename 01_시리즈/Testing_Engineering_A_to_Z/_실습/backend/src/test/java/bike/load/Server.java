package bike.load;

import org.testcontainers.mysql.MySQLContainer;

import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

/** 앱을 따로 된 자바 프로세스로 켜요. 부하를 보내는 쪽과 CPU와 메모리를 나눠 쓰지 않게요. */
record Server(Process process, int port) implements AutoCloseable {
    static Server start(Class<?> app, MySQLContainer db) throws Exception {
        int port;
        try (var s = new ServerSocket(0)) { port = s.getLocalPort(); }
        var p = new ProcessBuilder("java", "-Xmx512m", "-cp", System.getProperty("java.class.path"), app.getName(), "--server.port=" + port,
                "--spring.datasource.url=" + db.getJdbcUrl(), "--spring.datasource.username=" + db.getUsername(), "--spring.datasource.password=" + db.getPassword(), "--logging.level.root=ERROR")
                .redirectErrorStream(true).redirectOutput(Files.createTempFile("server", ".log").toFile()).start();
        for (long end = System.nanoTime() + 90_000_000_000L; ; Thread.sleep(100)) {
            try (var s = new Socket("localhost", port)) { return new Server(p, port); }
            catch (IOException notYet) { if (System.nanoTime() > end || !p.isAlive()) { p.destroy(); throw new AssertionError(app.getSimpleName() + "가 뜨지 않음"); } }
        }
    }
    @Override public void close() throws Exception { process.destroy(); process.waitFor(20, TimeUnit.SECONDS); }
}

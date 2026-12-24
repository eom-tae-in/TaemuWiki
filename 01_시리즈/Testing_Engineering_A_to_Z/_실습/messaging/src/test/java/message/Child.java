package message;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** 자바 프로세스를 따로 띄워요. 정말 죽는 장면은 같은 프로세스에서 흉내 낼 수 없어요. */
public class Child {
    public record End(int exit, List<String> lines) {}

    public static End run(String... words) throws Exception { return run(MessageApp.class, words); }

    // #region run
    public static End run(Class<?> main, String... words) throws Exception {
        var command = new ArrayList<>(List.of("java", "-Xmx256m", "-XX:TieredStopAtLevel=1",
                "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"),
                main.getName()));
        command.addAll(List.of(words));
        command.addAll(connection());                       // 같은 DB와 같은 Kafka
        Path out = Files.createTempFile("child", ".txt");
        var child = new ProcessBuilder(command)
                .redirectErrorStream(true).redirectOutput(out.toFile()).start();
        if (!child.waitFor(60, TimeUnit.SECONDS)) {
            child.destroyForcibly();
            throw new AssertionError("60초 안에 끝나지 않음: " + Files.readString(out));
        }
        return new End(child.exitValue(), Files.readAllLines(out));
    }
    // #endregion
    static List<String> connection() {
        return List.of("--spring.datasource.url=" + Containers.DB.getJdbcUrl(), "--spring.datasource.username=" + Containers.DB.getUsername(), "--spring.datasource.password=" + Containers.DB.getPassword(),
                "--spring.kafka.bootstrap-servers=" + Containers.KAFKA.getBootstrapServers());
    }
}

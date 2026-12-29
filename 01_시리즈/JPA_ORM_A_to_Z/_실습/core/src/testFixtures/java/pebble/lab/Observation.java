package pebble.lab;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 실험 하나의 관측 기록이에요. 테스트가 끝나면 기록/<db>/<이름>.txt로 저장하고,
 * 교재 본문은 이 파일을 그대로 옮겨 실어요. 그래서 본문의 실행 결과는 손으로 쓴 값이 아니에요.
 */
public final class Observation {

    private final String name;
    private final StringBuilder text = new StringBuilder();

    private Observation(String name) { this.name = name; }

    /** SQL 기록을 비우고 새 관측을 시작해요. */
    public static Observation start(String name) {
        SqlTrace.clear();
        return new Observation(name);
    }

    public Observation line(String format, Object... args) {
        text.append(args.length == 0 ? format : String.format(format, args)).append('\n');
        return this;
    }

    /** 지금까지 쌓인 SQL을 옮겨 적고 기록장을 비워요. */
    public Observation sql() { return sql(false); }

    public Observation sql(boolean withConnections) {
        text.append(SqlTrace.dump(withConnections));
        SqlTrace.clear();
        return this;
    }

    public String text() { return text.toString(); }

    public void save() {
        Path file = Path.of(System.getProperty("pebble.records", "build/records"), LabDb.kind(), name + ".txt");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text.toString().stripTrailing() + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

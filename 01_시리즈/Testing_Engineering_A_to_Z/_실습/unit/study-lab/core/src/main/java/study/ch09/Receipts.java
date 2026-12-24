package study.ch09;

import java.io.IOException;
import java.nio.file.*;

/** 영수증을 파일 끝에 한 줄씩 덧붙여요. */
public final class Receipts {
    private Receipts() {}

    public static void append(Path file, String line) throws IOException {
        Files.writeString(file, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}

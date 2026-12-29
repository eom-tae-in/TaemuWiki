package pebble.part9;

import java.nio.file.Files;
import java.nio.file.Path;

/** 어느 폴더에서 테스트를 실행해도 실습 맨 위의 파일을 찾아요. */
final class LabFiles {
    private LabFiles() {}

    static Path joinCheck() {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            if (Files.exists(dir.resolve("JoinCheck.java"))) return dir.resolve("JoinCheck.java");
        }
        throw new IllegalStateException("JoinCheck.java를 찾지 못했어요");
    }
}

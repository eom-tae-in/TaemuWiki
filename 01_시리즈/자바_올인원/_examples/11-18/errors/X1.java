import java.nio.file.*;
import java.util.*;
// X1: 람다 안에서 검사 예외를 던지는 메서드
class X1 {
    List<String> read(List<Path> paths) {
        return paths.stream().map(p -> Files.readString(p)).toList();
    }
}

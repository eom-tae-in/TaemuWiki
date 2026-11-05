import java.nio.file.*;
import java.util.*;
// X2: 메서드 참조여도 마찬가지
class X2 {
    List<String> read(List<Path> paths) {
        return paths.stream().map(Files::readString).toList();
    }
}

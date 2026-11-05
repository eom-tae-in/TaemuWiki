// 람다 안의 checked 예외: Function.apply는 throws가 없어요
import java.nio.file.*;
import java.util.*;
class R2 {
    List<String> readAll(List<Path> paths) {
        return paths.stream().map(p -> Files.readString(p)).toList();
    }
}

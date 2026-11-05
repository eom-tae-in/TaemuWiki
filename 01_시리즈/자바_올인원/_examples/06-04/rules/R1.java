// checked 예외를 던지는 메서드를 부르면서 잡지도, 선언하지도 않으면
import java.nio.file.*;
class R1 {
    String firstLine(Path p) {
        return Files.readAllLines(p).get(0);
    }
}

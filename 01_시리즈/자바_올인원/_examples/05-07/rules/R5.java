// JDK 20 Preview에 있던 "향상된 for의 레코드 패턴"은 21에서 빠졌어요
import java.util.*;
class R5 {
    record Point(int x, int y) {}
    void t(List<Point> ps) {
        for (Point(var x, var y) : ps) System.out.println(x + y);
    }
}

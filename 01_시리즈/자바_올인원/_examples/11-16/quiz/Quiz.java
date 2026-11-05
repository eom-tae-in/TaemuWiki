import java.util.stream.*;

/** 11-16 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        System.out.println("퀴즈 1: " + Stream.of(3, 1, 4, 1, 5).gather(Gatherers.scan(() -> 0, Math::max)).toList());
        System.out.println("퀴즈 2: " + Stream.of(1, 2, 3).gather(Gatherers.windowSliding(5)).toList()
                + " " + Stream.<Integer>empty().gather(Gatherers.windowSliding(5)).toList());
    }
}

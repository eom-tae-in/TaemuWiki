import java.util.*;
/** 컴파일러가 추론한 타입을 오류 메시지로 들여다보기 */
public class Reveal {
    public static void main(String[] args) {
        var mixed = List.of(1, 2.5);
        String a = mixed;                // 일부러 틀린 대입 → 오류 메시지에 추론된 타입이 나온다
        var mixed2 = List.of(1, "a");
        String b = mixed2;
    }
}

import java.util.*;

/** 일부러 컴파일되지 않는 파일: 고급 제네릭의 오류 메시지 읽기 */
public class AdvErrors {
    enum Color { RED } enum Size { S }
    static void a() { int r = Color.RED.compareTo(Size.S); }                 // (a) 다른 열거형끼리 비교
    static void b(List<?> list) { list.add(list.get(0)); }                   // (b) 같은 ?라도 같은 캡처가 아니다
    static void c() { new Builders.PlainCalzoneBuilder().addTopping(Builders.Topping.HAM).sauceInside(); }   // (c) 부모 메서드가 부모 타입을 돌려준다
    static abstract class MyEnum extends Enum<MyEnum> { }                    // (d) Enum을 직접 상속
}

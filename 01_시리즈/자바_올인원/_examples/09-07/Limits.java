import java.util.*;

/** 일부러 컴파일되지 않는 파일: 소거 때문에 생기는 제네릭의 한계 */
public class Limits<T> {
    List<int> nums;                                     // (a) 기본형은 타입 인자가 될 수 없다
    T make() { return new T(); }                        // (b) T가 무엇인지 모르니 생성 불가
    T[] arr = new T[10];                                // (c) 제네릭 배열 생성 불가
    List<String>[] lists = new List<String>[3];         // (d) 매개변수화된 타입의 배열도 불가
    static T shared;                                    // (e) 정적 멤버에서 T 사용 불가
    static class Oops<E> extends Exception {}           // (f) Throwable의 하위 클래스는 제네릭 불가
    <X extends Exception> void run() {
        try { } catch (X e) { }                         // (g) 타입 변수는 catch 불가
    }
}

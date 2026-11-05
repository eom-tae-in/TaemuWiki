import java.util.*;

/** 일부러 컴파일되지 않는 파일: raw 타입은 멤버의 제네릭까지 지운다, @SafeVarargs는 아무 데나 못 붙인다 */
public class RawErrors {
    static class Holder<T> {
        List<String> names() { return List.of("자바"); }   // T와 상관없는 List<String>
    }
    void use() {
        Holder raw = new Holder<>();
        for (String s : raw.names()) { }                     // (a) raw Holder의 names()는 raw List를 돌려준다
        Holder<?> wild = new Holder<>();
        for (String s : wild.names()) { }                    // OK: Holder<?>는 멤버의 제네릭을 지우지 않는다
    }
    @SafeVarargs
    final void notVarargs(List<String> list) { }             // (b) 가변인자가 아닌 메서드
    @SafeVarargs
    void overridable(List<String>... lists) { }              // (c) 재정의될 수 있는 인스턴스 메서드
}

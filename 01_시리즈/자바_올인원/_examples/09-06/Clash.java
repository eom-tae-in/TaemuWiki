import java.util.*;
public class Clash {
    void print(List<String> list) {}
    void print(List<Integer> list) {}                  // (a) 소거하면 둘 다 print(List)
    boolean check(Object o) { return o instanceof List<String>; }   // (b) 실행 중에 확인할 수 없는 타입
    <T> T make() { return new T(); }                   // (c) T가 무엇인지 실행 중에 모른다
}

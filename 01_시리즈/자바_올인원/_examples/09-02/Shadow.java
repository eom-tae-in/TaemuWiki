import java.util.*;
public class Shadow<T> {
    T value;
    <T> void put(T t) { System.out.println("메서드의 T = " + t.getClass().getSimpleName()); }  // 클래스의 T를 가린다
    public static void main(String[] a) {
        Shadow<String> s = new Shadow<>();
        s.put(42);                         // 클래스 T는 String인데 Integer가 들어간다
    }
}

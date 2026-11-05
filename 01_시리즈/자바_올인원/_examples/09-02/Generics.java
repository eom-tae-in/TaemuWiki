import java.util.*;
import java.util.function.*;

/** 제네릭 클래스·인터페이스·메서드 만들기 */
public class Generics {
    // ① 제네릭 클래스: 타입 매개변수 T를 클래스 이름 뒤에 선언
    static class Box<T> {
        private T value;
        Box(T value) { this.value = value; }
        T get() { return value; }
        void set(T value) { this.value = value; }
        <R> Box<R> map(Function<T, R> f) { return new Box<>(f.apply(value)); }   // 메서드 자신의 타입 매개변수 R
        static <T> Box<T> of(T value) { return new Box<>(value); }              // 정적 팩토리: 클래스의 T와 별개
        @Override public String toString() { return "Box[" + value + "]"; }
    }

    // ② 타입 매개변수 여러 개
    record Pair<A, B>(A first, B second) {
        Pair<B, A> swap() { return new Pair<>(second, first); }
    }

    // ③ 제네릭 인터페이스와 두 가지 구현 방식
    interface Converter<S, T> { T convert(S source); }
    static class StringLength implements Converter<String, Integer> {          // 타입을 정해서 구현
        public Integer convert(String s) { return s.length(); }
    }
    static class Identity<T> implements Converter<T, T> {                       // 타입 매개변수를 그대로 넘겨 구현
        public T convert(T t) { return t; }
    }

    // ④ 제네릭 메서드: 반환 타입 앞에 <T>
    static <T> T first(List<T> list) { return list.get(0); }
    static <T> void swap(T[] arr, int i, int j) { T tmp = arr[i]; arr[i] = arr[j]; arr[j] = tmp; }
    static <K, V> Map<V, K> invert(Map<K, V> m) {
        Map<V, K> r = new LinkedHashMap<>();
        m.forEach((k, v) -> r.put(v, k));
        return r;
    }

    public static void main(String[] args) {
        Box<String> b = new Box<>("자바");
        Box<Integer> len = b.map(String::length);
        System.out.println("① " + b + " → map(length) → " + len + ", Box.of(3.14) = " + Box.of(3.14));

        Pair<String, Integer> p = new Pair<>("나이", 30);
        System.out.println("② " + p + " → swap → " + p.swap());

        System.out.println("③ StringLength(\"제네릭\") = " + new StringLength().convert("제네릭")
                + ", Identity<Double>(2.5) = " + new Identity<Double>().convert(2.5));

        String[] arr = {"a", "b", "c"};
        swap(arr, 0, 2);
        System.out.println("④ first(List.of(10, 20)) = " + first(List.of(10, 20)) + ", swap → " + Arrays.toString(arr)
                + ", invert = " + invert(Map.of("one", 1)));

        // ⑤ 타입 인자를 직접 적기(type witness)
        List<String> empty = Collections.<String>emptyList();
        System.out.println("⑤ Generics.<String>first(List.of(\"x\")) = " + Generics.<String>first(List.of("x")) + ", empty = " + empty);

        // ⑥ 실행 중에는 같은 클래스
        System.out.println("⑥ Box<String>.class == Box<Integer>.class ? " + (new Box<String>("a").getClass() == new Box<Integer>(1).getClass())
                + ", 이름 = " + b.getClass().getName());
    }
}

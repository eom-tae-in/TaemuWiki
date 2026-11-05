import java.util.*;

/** 바운디드 타입: 타입 매개변수에 "이런 타입만" 조건 걸기 */
public class Bounds {
    // ① 상한 하나: Comparable인 타입만 → compareTo를 부를 수 있다
    static <T extends Comparable<T>> T max(List<T> list) {
        T best = list.get(0);
        for (T x : list) if (x.compareTo(best) > 0) best = x;
        return best;
    }

    // ② 하위 클래스까지 받으려면 Comparable<? super T>
    static <T extends Comparable<? super T>> T maxFlexible(List<T> list) {
        T best = list.get(0);
        for (T x : list) if (x.compareTo(best) > 0) best = x;
        return best;
    }

    static class Animal implements Comparable<Animal> {
        final String name; final int weight;
        Animal(String name, int weight) { this.name = name; this.weight = weight; }
        public int compareTo(Animal o) { return Integer.compare(weight, o.weight); }
        public String toString() { return name + "(" + weight + ")"; }
    }
    static class Dog extends Animal { Dog(String n, int w) { super(n, w); } }   // Comparable<Dog>가 아니라 Comparable<Animal>

    // ③ 다중 바운드: 클래스가 먼저, 인터페이스는 & 로
    static <T extends Number & Comparable<T>> double spreadOf(List<T> list) {
        T min = list.get(0), max = list.get(0);
        for (T x : list) { if (x.compareTo(min) < 0) min = x; if (x.compareTo(max) > 0) max = x; }
        return max.doubleValue() - min.doubleValue();     // Number의 메서드 + Comparable의 메서드 둘 다
    }

    // ④ 클래스의 타입 매개변수에도
    static class Stat<T extends Number> {
        private final List<T> values = new ArrayList<>();
        void add(T v) { values.add(v); }
        double average() { return values.stream().mapToDouble(Number::doubleValue).average().orElse(0); }
    }

    public static void main(String[] args) {
        System.out.println("① max(정수) = " + max(List.of(3, 9, 4)) + ", max(문자열) = " + max(List.of("kiwi", "apple", "pear")));
        List<Dog> dogs = List.of(new Dog("콩이", 8), new Dog("보리", 12), new Dog("하루", 5));
        System.out.println("② maxFlexible(List<Dog>) = " + maxFlexible(dogs) + "   (max(dogs)는 컴파일 오류 — BoundErrors.java)");
        System.out.println("③ spreadOf(정수) = " + spreadOf(List.of(3, 9, 4)) + ", spreadOf(실수) = " + spreadOf(List.of(1.5, 0.25)));
        Stat<Integer> s = new Stat<>(); s.add(10); s.add(20); s.add(45);
        System.out.println("④ Stat<Integer>.average() = " + s.average());
    }
}

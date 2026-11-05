import java.util.*;

public class BoundErrors {
    static <T> T maxNoBound(List<T> list) {
        T best = list.get(0);
        for (T x : list) if (x.compareTo(best) > 0) best = x;   // (a) T에는 compareTo가 없다
        return best;
    }
    static <T extends Comparable<T>> T max(List<T> list) { return list.get(0); }
    static class Animal implements Comparable<Animal> { public int compareTo(Animal o) { return 0; } }
    static class Dog extends Animal {}
    static class Stat<T extends Number> {}
    static <T extends Comparable<T> & Number> void wrongOrder(T t) {}   // (d) 클래스는 맨 앞에
    public static void main(String[] args) {
        List<Dog> dogs = List.of(new Dog());
        max(dogs);                                                     // (b) Dog는 Comparable<Dog>가 아니다
        Stat<String> st = new Stat<>();                                // (c) String은 Number가 아니다
    }
}

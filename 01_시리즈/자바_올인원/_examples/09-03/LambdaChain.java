import java.util.*;
public class LambdaChain {
    record Person(String name, int age) {}
    public static void main(String[] args) {
        List<Person> people = new ArrayList<>();
        people.sort(Comparator.comparing(p -> p.age()).reversed());   // ❌ p가 Object로 추론된다
    }
}

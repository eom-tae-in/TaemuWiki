import java.util.*;
import java.util.function.*;

/** 타입 추론: 다이아몬드, 인자로부터, 대상 타입으로부터 */
public class Infer {
    record Person(String name, int age) {}

    static <T> List<T> pair(T a, T b) { return List.of(a, b); }
    static void printAll(List<String> names) { System.out.println("   printAll" + names); }

    public static void main(String[] args) {
        // ① 다이아몬드: 왼쪽에서 타입 인자를 가져온다
        Map<String, List<Integer>> scores = new HashMap<>();            // 자바 6: new HashMap<String, List<Integer>>()
        scores.computeIfAbsent("김자바", k -> new ArrayList<>()).add(90);
        System.out.println("① " + scores);

        // ② 익명 클래스에도 다이아몬드(9+)
        Comparator<String> byLen = new Comparator<>() {
            public int compare(String a, String b) { return Integer.compare(a.length(), b.length()); }
        };
        List<String> words = new ArrayList<>(List.of("ccc", "a", "bb"));
        words.sort(byLen);
        System.out.println("② " + words);

        // ③ 인자로부터: 두 인자의 공통 상위 타입으로
        List<Integer> ints = pair(1, 2);
        List<Number> nums = pair(1, 2.5);                                  // Integer와 Double → Number로 맞춰 줌(대상 타입)
        System.out.println("③ " + ints + " " + nums);

        // ④ 대상 타입(target type)으로부터: 인자가 없는 제네릭 메서드
        List<String> none = Collections.emptyList();                      // 대입 대상에서 T = String
        printAll(Collections.emptyList());                                // 메서드 인자 자리에서도(8+)
        Supplier<List<String>> s = ArrayList::new;
        System.out.println("④ " + none + " " + s.get());

        // ⑤ var + 다이아몬드 = ArrayList<Object>
        var anything = new ArrayList<>();
        anything.add("문자열"); anything.add(42);                         // 경고도 없이 들어간다
        var strings = new ArrayList<String>();
        System.out.println("⑤ var + <> → " + anything + " (원소 타입 Object), var + <String> → " + strings);

        // ⑥ 람다 체인: 추론은 '바로 그 호출'까지만
        List<Person> people = new ArrayList<>(List.of(new Person("이", 30), new Person("김", 25), new Person("박", 35)));
        people.sort(Comparator.comparing(Person::name).reversed());       // 메서드 참조는 타입을 스스로 말한다
        System.out.println("⑥ 이름 역순 " + people.stream().map(Person::name).toList());
        people.sort(Comparator.comparing((Person p) -> p.age()).reversed()); // 람다는 매개변수 타입을 적어 준다
        System.out.println("   나이 역순 " + people.stream().map(Person::age).toList());
    }
}

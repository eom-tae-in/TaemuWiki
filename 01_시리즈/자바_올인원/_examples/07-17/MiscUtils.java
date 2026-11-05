import java.util.*;
import java.util.stream.*;

/** 그 밖의 작은 유틸들 */
public class MiscUtils {
    public static void main(String[] args) {
        // ① StringJoiner / String.join
        StringJoiner sj = new StringJoiner(", ", "[", "]").setEmptyValue("(비어 있음)");
        System.out.println("① 빈 StringJoiner: " + sj);
        List.of("a", "b", "c").forEach(sj::add);
        System.out.println("   채운 뒤: " + sj + ", String.join: " + String.join("/", "2026", "10", "23"));

        // ② Comparator 조합
        record Person(String name, int age) {
            @Override public String toString() { return name + " " + age; } // 기본은 Person[name=김, age=30]
        }
        List<Person> people = new ArrayList<>(List.of(new Person("김", 30), new Person("이", 25), new Person("김", 25)));
        people.sort(Comparator.comparing(Person::name).thenComparingInt(Person::age));
        System.out.println("② 이름→나이 정렬: " + people);

        // ③ Optional 체이닝
        Optional<String> found = Stream.of("a", "bb", "ccc").filter(s -> s.length() == 2).findFirst();
        System.out.println("③ Optional: " + found.map(String::toUpperCase).orElse("없음"));

        // ④ Arrays 유틸
        int[] arr = {5, 3, 8, 1, 9, 2};
        int[] sorted = arr.clone();
        Arrays.sort(sorted);
        System.out.println("④ Arrays.sort: " + Arrays.toString(sorted) + ", binarySearch(8)="
                + Arrays.binarySearch(sorted, 8) + ", stream().sum()=" + Arrays.stream(arr).sum());

        // ⑤ Map 팩토리와 getOrDefault/merge
        Map<String, Integer> counts = new HashMap<>();
        for (String w : "a b a c b a".split(" ")) counts.merge(w, 1, Integer::sum);
        System.out.println("⑤ 단어 세기(merge): " + counts);
    }
}

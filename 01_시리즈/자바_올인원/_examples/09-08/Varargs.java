import java.util.*;

/** 제네릭 가변인자: 편리하지만 구멍이 두 개 */
public class Varargs {
    // (a) 가변인자 배열에 무언가를 저장 — 위험
    static void dangerous(List<String>... stringLists) {
        Object[] array = stringLists;
        array[0] = List.of(42);                    // 배열 저장 검사는 "List인가?"만 본다 → 통과
        String s = stringLists[0].get(0);          // 여기서 ClassCastException
    }

    // (b) 가변인자 배열을 밖으로 노출 — 위험
    static <T> T[] toArray(T... args) { return args; }
    static <T> T[] firstTwo(T a, T b, T c) {
        return toArray(a, b);                      // 여기서 T는 아직 모르니 Object[]가 만들어진다
    }

    // (c) 안전: 배열을 읽기만 하고, 밖에 내보내지 않는다 → @SafeVarargs로 약속
    @SafeVarargs
    static <T> List<T> flatten(List<? extends T>... lists) {
        List<T> result = new ArrayList<>();
        for (List<? extends T> l : lists) result.addAll(l);
        return result;
    }

    // (d) 대안: 가변인자 대신 List를 받는다
    static <T> List<T> flattenAll(List<? extends List<? extends T>> lists) {
        List<T> result = new ArrayList<>();
        for (List<? extends T> l : lists) result.addAll(l);
        return result;
    }

    public static void main(String[] args) {
        try { dangerous(List.of("가")); }
        catch (ClassCastException e) { System.out.println("(a) dangerous → " + e.getMessage().replaceAll(" \\(.*", "")); }

        try {
            String[] two = firstTwo("가", "나", "다");
            System.out.println(Arrays.toString(two));
        } catch (ClassCastException e) {
            System.out.println("(b) String[] two = firstTwo(...) → " + e.getMessage().replaceAll(" \\(.*", ""));
        }
        Object[] ok = firstTwo("가", "나", "다");
        System.out.println("    Object[]로 받으면 → " + Arrays.toString(ok) + " (" + ok.getClass().getSimpleName() + ")");

        System.out.println("(c) flatten(List.of(1,2), List.of(3)) → " + flatten(List.of(1, 2), List.of(3)));
        System.out.println("(d) flattenAll(List.of(List.of(1,2), List.of(3))) → " + flattenAll(List.of(List.of(1, 2), List.of(3))));
    }
}

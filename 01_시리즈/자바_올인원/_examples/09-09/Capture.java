import java.util.*;

/** 와일드카드 캡처: 같은 ?라도 매번 새 이름(CAP#n), 도우미 메서드로 이름 붙이기, var의 상향 투영 */
public class Capture {
    // ① 공개 API는 List<?>, 구현은 이름 있는 T로
    static void rotate(List<?> list) { rotateHelper(list); }
    private static <T> void rotateHelper(List<T> list) {
        if (list.isEmpty()) return;
        T last = list.remove(list.size() - 1);
        list.add(0, last);
    }

    // ② Map<?, ?>도 같은 요령: 키·값 타입을 이름 붙여 잡는다
    static void swapFirstTwoValues(Map<String, ?> map, String k1, String k2) { swapHelper(map, k1, k2); }
    private static <V> void swapHelper(Map<String, V> map, String k1, String k2) {
        V v1 = map.get(k1);
        map.put(k1, map.get(k2));
        map.put(k2, v1);
    }

    public static void main(String[] args) {
        List<Integer> nums = new ArrayList<>(List.of(1, 2, 3, 4));
        rotate(nums);
        List<String> words = new ArrayList<>(List.of("가", "나", "다"));
        rotate(words);
        System.out.println("① rotate → " + nums + ", " + words);

        Map<String, Integer> scores = new LinkedHashMap<>(Map.of("철수", 90));
        scores.put("영희", 70);
        swapFirstTwoValues(scores, "철수", "영희");
        System.out.println("② swap → " + scores);

        // ③ 중첩된 와일드카드는 캡처되지 않는다: List<List<?>>는 "아무 리스트나 담는 리스트"
        List<List<?>> mixed = new ArrayList<>();
        mixed.add(List.of(1, 2));
        mixed.add(List.of("가"));
        System.out.println("③ List<List<?>>에 서로 다른 리스트 → " + mixed);

        // ④ var는 캡처 타입을 이름 있는 타입으로 '올려서' 정한다(상향 투영)
        List<? extends Number> someNums = List.of(1, 2.5);
        var first = someNums.get(0);                   // CAP#1 → Number
        Number n = first;
        var same = someNums;                           // List<CAP#1> → List<? extends Number>
        List<? extends Number> back = same;
        System.out.println("④ var first = someNums.get(0) → 정적 타입 Number, 값 " + n + " (" + first.getClass().getSimpleName() + "), var same → " + back);
    }
}

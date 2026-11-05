import java.util.*;

/** 선택적 연산(UnsupportedOperationException), 뷰(view), 반복 순서 — 지도를 읽는 세 가지 감각 */
public class Views {
    static String tryAdd(String label, List<String> list) {
        try { list.add("라"); return label + " add → OK " + list; }
        catch (UnsupportedOperationException e) { return label + " add → UnsupportedOperationException"; }
    }
    public static void main(String[] args) {
        // ① 같은 List 인터페이스라도 지원하는 연산이 다르다(선택적 연산)
        System.out.println("① " + tryAdd("new ArrayList<>(…)", new ArrayList<>(List.of("가", "나"))));
        System.out.println("   " + tryAdd("List.of(…)", List.of("가", "나")));
        List<String> fixed = Arrays.asList("가", "나");
        fixed.set(0, "다");
        System.out.println("   " + tryAdd("Arrays.asList(…) [set은 OK: " + fixed + "]", fixed));

        // ② 뷰: 원본을 들여다보는 창 — 뷰를 바꾸면 원본이 바뀐다
        Map<String, Integer> stock = new HashMap<>(Map.of("사과", 3, "배", 0, "감", 5));
        stock.values().removeIf(v -> v == 0);              // 값 뷰에서 지우면 맵에서 지워진다
        stock.keySet().remove("감");                       // 키 뷰도 마찬가지
        System.out.println("② values().removeIf(0)·keySet().remove(감) 후 맵 → " + stock);
        List<Integer> nums = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
        nums.subList(1, 4).clear();                         // 구간 삭제의 정석
        System.out.println("   subList(1,4).clear() 후 → " + nums);
        List<Integer> ro = Collections.unmodifiableList(nums);
        nums.add(99);
        System.out.println("   unmodifiableList는 뷰라서 원본 변경이 보여요 → " + ro);

        // ③ 같은 원소, 다른 반복 순서
        List<String> in = List.of("바나나", "사과", "체리", "가지", "딸기");
        System.out.println("③ HashSet " + new HashSet<>(in) + " / LinkedHashSet " + new LinkedHashSet<>(in) + " / TreeSet " + new TreeSet<>(in));

        // ④ RandomAccess: 인덱스 접근이 빠르다는 표시(마커 인터페이스)
        System.out.println("④ ArrayList RandomAccess? " + (new ArrayList<>() instanceof RandomAccess)
                + ", LinkedList RandomAccess? " + (new LinkedList<>() instanceof RandomAccess));
    }
}

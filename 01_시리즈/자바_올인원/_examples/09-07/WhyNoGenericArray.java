import java.util.*;

/** 제네릭 배열을 허용했다면 생겼을 구멍: 배열의 저장 검사는 List까지만 본다 */
public class WhyNoGenericArray {
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void main(String[] args) {
        List<String>[] lists = new List[1];          // new List<String>[1]은 금지라 raw 배열로 우회(경고)
        Object[] objs = lists;                       // 배열은 공변이라 OK
        objs[0] = List.of(42);                       // 실행 중 저장 검사: "List인가?" → 통과!
        System.out.println("① 배열 런타임 타입 = " + lists.getClass().getSimpleName() + ", objs[0] = List.of(42) 저장 통과");
        try {
            String s = lists[0].get(0);              // 꺼내서 String으로 쓰는 순간 터진다
            System.out.println(s);
        } catch (ClassCastException e) {
            System.out.println("② String s = lists[0].get(0) → " + e.getMessage().replaceAll(" \\(.*", ""));
        }
        List<?>[] wild = new List<?>[1];             // 비한정 와일드카드 배열은 허용(실체화 가능 타입)
        wild[0] = List.of(42);
        System.out.println("③ new List<?>[1] 허용 → " + wild[0].get(0) + " (꺼내면 Object라 안전)");
    }
}

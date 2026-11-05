import java.math.BigDecimal;
import java.util.*;

/** 힙 오염: 넣은 곳이 아니라 꺼낸 곳에서 터진다(또는 아예 조용히 틀린다) */
public class HeapPollution {
    @SuppressWarnings({"rawtypes", "unchecked"})
    static void legacyAdd(List list) { list.add(42); }                 // 옛 코드: raw List로 받는다

    @SuppressWarnings({"rawtypes", "unchecked"})
    static List<Long> loadIds() {                                       // DB가 숫자를 BigDecimal로 준다고 해 보자
        List raw = new ArrayList();
        raw.add(new BigDecimal("42")); raw.add(new BigDecimal("7"));
        return raw;                                                     // unchecked 변환: List → List<Long>
    }

    public static void main(String[] args) {
        // ① 오염은 조용히 일어난다
        List<String> names = new ArrayList<>(List.of("자바"));
        legacyAdd(names);
        System.out.println("① 오염 직후: size=" + names.size() + ", " + names + "  ← 아무 예외 없음");

        // ② 구체 타입으로 꺼내는 곳에서 터진다
        try {
            for (String n : names) System.out.println("   " + n.length() + "글자: " + n);
        } catch (ClassCastException e) {
            System.out.println("② for (String n : names) → " + e.getMessage().replaceAll(" \\(.*", ""));
        }

        // ③ 예외조차 없이 틀리는 경우: equals가 타입을 따진다
        List<Long> ids = loadIds();
        System.out.println("③ ids=" + ids + ", ids.contains(42L) = " + ids.contains(42L) + "  ← 42가 있는데 false");
        try {
            long first = ids.get(0);
            System.out.println(first);
        } catch (ClassCastException e) {
            System.out.println("   long first = ids.get(0) → " + e.getMessage().replaceAll(" \\(.*", ""));
        }

        // ④ checkedList: 넣는 순간 검사해서 오염 지점을 잡아 준다
        List<String> guarded = Collections.checkedList(new ArrayList<>(), String.class);
        try {
            legacyAdd(guarded);
        } catch (ClassCastException e) {
            System.out.println("④ checkedList에 legacyAdd → " + e.getMessage() + " @ " + e.getStackTrace()[2]);
        }
    }
}

import java.util.*;

/** 제네릭 이전(자바 1.4까지)의 컬렉션: 무엇이든 넣고, 꺼낼 때 캐스팅 */
public class Before {
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void main(String[] args) {
        List names = new ArrayList();          // 무엇이 들어 있는지 타입이 말해 주지 않는다
        names.add("김자바");
        names.add("이스칼라");
        addLegacy(names);                       // 멀리 떨어진 코드가 Integer를 넣었다

        int total = 0;
        for (int i = 0; i < names.size(); i++) {
            try {
                String n = (String) names.get(i);   // 꺼낼 때마다 캐스팅
                total += n.length();
            } catch (ClassCastException e) {
                System.out.println("① " + i + "번째에서 터짐 → " + e.getMessage());
            }
        }
        System.out.println("   글자 수 합 = " + total + " (넣은 곳은 addLegacy, 터진 곳은 여기)");

        // ② checkedList: 넣는 순간에 검사하는 안전망
        List<String> safe = Collections.checkedList(new ArrayList<>(), String.class);
        try { addLegacy(safe); } catch (ClassCastException e) { System.out.println("② checkedList → 넣는 순간 " + e.getMessage()); }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static void addLegacy(List list) { list.add(42); }      // 옛 라이브러리 흉내
}

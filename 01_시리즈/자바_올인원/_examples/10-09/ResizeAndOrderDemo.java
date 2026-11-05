import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * 10-09 HashMap 동작 원리 — 리사이즈 시점과 순회 순서 변화를 관찰
 * ⚠️ 테이블 크기를 보려고 리플렉션을 쓰는 실험용 코드예요.
 * 실행: java --add-opens java.base/java.util=ALL-UNNAMED ResizeAndOrderDemo.java
 */
public class ResizeAndOrderDemo {

    static int capacity(HashMap<?, ?> map) throws Exception {
        Field f = HashMap.class.getDeclaredField("table");
        f.setAccessible(true);
        Object[] table = (Object[]) f.get(map);
        return table == null ? 0 : table.length;
    }

    public static void main(String[] args) throws Exception {
        // 1) 기본 생성자: 테이블은 첫 put 때 만들어진다 (지연 생성)
        HashMap<Integer, String> map = new HashMap<>();
        System.out.println("생성 직후 테이블 크기: " + capacity(map));
        for (int i = 1; i <= 13; i++) {
            map.put(i * 100, "v" + i);
            if (i == 1 || i == 12 || i == 13) {
                System.out.println(i + "개 넣은 뒤 테이블 크기: " + capacity(map));
            }
        }

        // 2) 리사이즈 전후로 순회 순서가 바뀐다
        HashMap<Integer, String> order = new HashMap<>();
        for (int k : new int[]{17, 1, 33}) order.put(k, "x");
        System.out.println("테이블 16일 때 순서: " + order.keySet());
        for (int k = 100; k < 110; k++) order.put(k, "y"); // 13개가 되어 리사이즈 발생
        order.keySet().removeIf(k -> k >= 100);
        System.out.println("테이블 " + capacity(order) + "일 때 순서: " + order.keySet());

        // 3) 초기 용량: new HashMap<>(100) vs HashMap.newHashMap(100)  (☕19+)
        HashMap<Integer, Integer> a = new HashMap<>(100);
        HashMap<Integer, Integer> b = HashMap.newHashMap(100);
        a.put(0, 0); b.put(0, 0);
        System.out.println("첫 put 직후 → new HashMap<>(100): " + capacity(a)
                + ", HashMap.newHashMap(100): " + capacity(b));
        for (int i = 1; i < 100; i++) { a.put(i, i); b.put(i, i); }
        System.out.println("100개 넣은 뒤 → new HashMap<>(100): " + capacity(a)
                + ", HashMap.newHashMap(100): " + capacity(b));
    }
}

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * 10-09 HashMap 동작 원리 — 충돌이 쌓일 때 테이블 크기와 버킷 모양이 어떻게 바뀌는지 관찰
 * ⚠️ 내부 필드를 리플렉션으로 엿보는 "실험용" 코드예요. 실무 코드에서는 절대 쓰지 마세요.
 * 실행: java --add-opens java.base/java.util=ALL-UNNAMED TreeifyExperiment.java
 */
public class TreeifyExperiment {

    /** hashCode가 전부 42로 같은 "최악의 키" — 모든 키가 같은 버킷에 몰린다 */
    record BadKey(int id) implements Comparable<BadKey> {
        @Override public int hashCode() { return 42; }
        @Override public int compareTo(BadKey o) { return Integer.compare(id, o.id); }
    }

    public static void main(String[] args) throws Exception {
        Map<BadKey, Integer> map = new HashMap<>();
        Field tableField = HashMap.class.getDeclaredField("table");
        tableField.setAccessible(true);

        for (int i = 1; i <= 12; i++) {
            map.put(new BadKey(i), i);
            Object[] table = (Object[]) tableField.get(map);
            int index = (table.length - 1) & (42 ^ (42 >>> 16));
            String binType = table[index].getClass().getSimpleName();
            System.out.printf("키 %2d개 → 테이블 크기 %3d, 버킷[%2d] 노드 종류 = %s%n",
                    i, table.length, index, binType);
        }
    }
}

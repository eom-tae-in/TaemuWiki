import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 10-09 HashMap 동작 원리 — 키를 넣은 뒤 바꾸면 영영 못 찾는다
 * 실행: java MutableKeyTrap.java
 */
public class MutableKeyTrap {
    public static void main(String[] args) {
        List<String> key = new ArrayList<>(List.of("a"));
        Map<List<String>, String> map = new HashMap<>();
        map.put(key, "값");

        key.add("b"); // ❌ 키의 내용(=hashCode)이 바뀌었다

        System.out.println("get(key)         = " + map.get(key));
        System.out.println("containsKey(key) = " + map.containsKey(key));
        System.out.println("size()           = " + map.size());
        System.out.println("값은 여전히 안에  = " + map.values());
    }
}

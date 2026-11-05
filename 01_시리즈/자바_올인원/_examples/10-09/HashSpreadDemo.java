import java.util.HashMap;
import java.util.Map;

/**
 * 10-09 HashMap 동작 원리 — 해시 → 인덱스 계산을 직접 따라가 보는 예제
 * 실행: java HashSpreadDemo.java
 */
public class HashSpreadDemo {

    // HashMap.hash()와 똑같은 계산 (JDK 25 java.util.HashMap#hash)
    static int spread(Object key) {
        int h;
        return (key == null) ? 0 : (h = key.hashCode()) ^ (h >>> 16);
    }

    public static void main(String[] args) {
        int n = 16; // 기본 테이블 크기
        for (String key : new String[]{"apple", "banana", "cherry", "Aa", "BB"}) {
            int h = key.hashCode();
            int spread = spread(key);
            int index = (n - 1) & spread;
            System.out.printf("%-7s hashCode=%11d  spread=%11d  index=%2d%n",
                    key, h, spread, index);
        }

        // "Aa"와 "BB"는 hashCode가 같다 → 같은 버킷 (충돌)
        System.out.println("\"Aa\".hashCode() == \"BB\".hashCode() ? "
                + ("Aa".hashCode() == "BB".hashCode()));

        // 위쪽 비트만 다른 키들: 섞지 않으면 전부 0번 칸, 섞으면 흩어진다
        System.out.println("-- 위쪽 비트만 다른 키 (Integer의 hashCode는 값 그대로) --");
        for (int key : new int[]{65_536, 131_072, 196_608}) {
            System.out.printf("%7d  섞기 전 index=%d  섞은 후 index=%d%n",
                    key, (n - 1) & key, (n - 1) & spread(key));
        }

        Map<String, Integer> map = new HashMap<>();
        map.put("Aa", 1);
        map.put("BB", 2);           // 같은 버킷이지만 equals가 다르므로 둘 다 저장
        map.put(null, 0);           // null 키도 허용 (해시 0 → 0번 버킷)
        System.out.println(map.get("Aa") + ", " + map.get("BB") + ", " + map.get(null));
    }
}

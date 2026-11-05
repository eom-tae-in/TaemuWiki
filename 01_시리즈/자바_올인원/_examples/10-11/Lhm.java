import java.util.*;

/** LinkedHashMap: 해시 테이블 + 이중 연결 리스트 — 넣은 순서, 접근 순서, LRU 캐시 */
public class Lhm {
    /** 몇 줄짜리 LRU 캐시: 접근 순서 모드 + 가장 오래된 항목 자동 제거 */
    static final class LruCache<K, V> extends LinkedHashMap<K, V> {
        private final int max;
        LruCache(int max) { super(16, 0.75f, true); this.max = max; }        // 세 번째 인자 true = 접근 순서
        @Override protected boolean removeEldestEntry(Map.Entry<K, V> eldest) { return size() > max; }
    }

    public static void main(String[] args) {
        List<String> fruits = List.of("바나나", "사과", "체리", "가지", "딸기");
        Map<String, Integer> hash = new HashMap<>(), linked = new LinkedHashMap<>();
        for (String f : fruits) { hash.put(f, f.length()); linked.put(f, f.length()); }
        System.out.println("① HashMap 순서 " + hash.keySet() + " / LinkedHashMap 순서 " + linked.keySet());

        linked.put("바나나", 99);                                   // 이미 있는 키를 다시 넣기
        System.out.println("② 있는 키 다시 put → 순서 그대로 " + linked.keySet() + ", 값만 " + linked.get("바나나"));

        Map<String, Integer> access = new LinkedHashMap<>(16, 0.75f, true);
        for (String f : fruits) access.put(f, 0);
        access.get("바나나"); access.get("체리");
        System.out.println("③ 접근 순서 모드: get(바나나)·get(체리) 후 → " + access.keySet() + "  (맨 뒤가 가장 최근)");

        LruCache<String, String> cache = new LruCache<>(3);
        StringBuilder log = new StringBuilder();
        for (String op : List.of("A", "B", "C", "A", "D", "B", "E")) {
            if (cache.get(op) == null) cache.put(op, op.toLowerCase());
            log.append(op).append("→").append(cache.keySet()).append(' ');
        }
        System.out.println("④ LRU(최대 3): " + log.toString().trim());

        try { for (String k : access.keySet()) access.get(k); }
        catch (ConcurrentModificationException e) { System.out.println("⑤ 접근 순서 모드에서 반복 중 get → ConcurrentModificationException (get도 구조 변경!)"); }

        LinkedHashMap<String, Integer> seq = new LinkedHashMap<>(Map.of("b", 2));
        seq.putFirst("a", 1); seq.putLast("c", 3);
        System.out.println("⑥ 21: putFirst·putLast → " + seq + ", firstEntry=" + seq.firstEntry() + ", pollLastEntry=" + seq.pollLastEntry()
                + ", reversed=" + seq.reversed());
    }
}

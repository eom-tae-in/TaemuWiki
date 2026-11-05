import java.util.*;

/** LinkedHashMap 엔트리는 HashMap 노드보다 얼마나 클까 — 10-02의 SizeAgent 사용 */
public class EntrySize {
    public static void main(String[] args) {
        Map<Integer, Integer> h = new HashMap<>(Map.of(1, 1)), l = new LinkedHashMap<>(Map.of(1, 1));
        System.out.println("HashMap.Node = " + SizeAgent.sizeOf(h.entrySet().iterator().next()) + "B, LinkedHashMap.Entry = "
                + SizeAgent.sizeOf(l.entrySet().iterator().next()) + "B (before·after 참조 2개 추가)");
    }
}

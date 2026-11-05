import java.util.*;

/** 10-18 Sequenced Collections — ①~⑧ (JDK 21+) */
public class SeqDemo {
    public static void main(String[] args) {
        // ① 예전: 처음과 끝을 꺼내는 방법이 제각각
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        Deque<String> deque = new ArrayDeque<>(List.of("a", "b", "c"));
        SortedSet<String> sorted = new TreeSet<>(List.of("c", "a", "b"));
        LinkedHashSet<String> linked = new LinkedHashSet<>(List.of("a", "b", "c"));
        String lastOfLinked = null;
        for (String s : linked) lastOfLinked = s;                                  // 끝까지 돌아야 했어요
        System.out.println("① 예전 방식: " + list.get(list.size() - 1) + " " + deque.peekLast() + " " + sorted.last() + " " + lastOfLinked);

        // ② 21: 모두 SequencedCollection — 같은 이름으로
        List<SequencedCollection<String>> all = List.of(list, deque, sorted, linked, List.of("a", "b", "c"));
        StringBuilder sb = new StringBuilder();
        for (SequencedCollection<String> sc : all) sb.append(sc.getFirst()).append(sc.getLast()).append(' ');
        System.out.println("② getFirst+getLast → " + sb.toString().trim());

        // ③ reversed()는 뷰: 쓰면 원본에 반영돼요
        List<String> rev = list.reversed();
        rev.add("z");                                 // 뒤집힌 뷰의 '끝' = 원본의 '앞'
        System.out.println("③ reversed() → " + rev + " / 뷰에 add(z) 후 원본 " + list + " / reversed().reversed()==원본? " + (rev.reversed() == list));

        // ④ LinkedHashSet·LinkedHashMap: 위치를 정해 넣기
        LinkedHashSet<String> lhs = new LinkedHashSet<>(List.of("a", "b", "c"));
        lhs.addFirst("c");
        LinkedHashMap<String, Integer> lhm = new LinkedHashMap<>();
        lhm.put("x", 1); lhm.put("y", 2); lhm.put("z", 3);
        lhm.putFirst("z", 30);
        Map.Entry<String, Integer> first = lhm.firstEntry();
        System.out.println("④ LinkedHashSet.addFirst(c) → " + lhs + " / LinkedHashMap.putFirst(z, 30) → " + lhm
                + " / firstEntry " + first + " lastEntry " + lhm.lastEntry() + " / 키 역순 " + lhm.sequencedKeySet().reversed());

        // ⑤ firstEntry()는 스냅숏 — setValue 불가, pollFirstEntry는 꺼내며 지움
        System.out.println("⑤ firstEntry().setValue → " + attempt(() -> first.setValue(0)) + " / pollFirstEntry → " + lhm.pollFirstEntry() + " → " + lhm);

        // ⑥ 빈 컬렉션과 정렬된 집합의 예외
        List<String> empty = new ArrayList<>();
        System.out.println("⑥ 빈 리스트 get(0) → " + attempt(() -> empty.get(0)) + " / getFirst() → " + attempt(empty::getFirst)
                + " / TreeSet.addFirst → " + attempt(() -> { sorted.addFirst("0"); return "ok"; })
                + " / List.of().reversed().add → " + attempt(() -> List.of("a").reversed().add("b")));

        // ⑦ 누가 Sequenced인가
        Object[] cands = {new HashSet<>(), new LinkedHashSet<>(), new TreeSet<>(), new ArrayList<>(), new ArrayDeque<>(), new PriorityQueue<>(),
                List.of(), Set.of(), new HashMap<>().keySet(), new LinkedHashMap<>().keySet()};
        String[] names = {"HashSet", "LinkedHashSet", "TreeSet", "ArrayList", "ArrayDeque", "PriorityQueue", "List.of", "Set.of", "HashMap.keySet", "LinkedHashMap.keySet"};
        StringBuilder who = new StringBuilder();
        for (int i = 0; i < cands.length; i++) who.append(names[i]).append(cands[i] instanceof SequencedCollection ? "✅ " : "❌ ");
        System.out.println("⑦ " + who.toString().trim());
        System.out.println("  HashMap instanceof SequencedMap? " + (new HashMap<>() instanceof SequencedMap) + " / TreeMap? " + (new TreeMap<>() instanceof SequencedMap));

        // ⑧ LinkedList는 List이면서 Deque — reversed()의 반환형
        LinkedList<Integer> ll = new LinkedList<>(List.of(1, 2, 3));
        LinkedList<Integer> llr = ll.reversed();
        System.out.println("⑧ LinkedList.reversed()의 타입 → " + llr.getClass().getName() + " " + llr);
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}

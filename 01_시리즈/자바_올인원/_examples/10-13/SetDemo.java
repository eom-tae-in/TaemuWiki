import java.lang.reflect.Field;
import java.util.*;

/** 10-13 Set 구현체 — ①~⑨. 실행: java --add-opens java.base/java.util=ALL-UNNAMED -cp out SetDemo */
public class SetDemo {
    public static void main(String[] args) throws Exception {
        List<String> fruits = List.of("banana", "apple", "cherry", "date", "fig", "elderberry");

        // ① 세 구현체의 반복 순서
        System.out.println("① HashSet       → " + new HashSet<>(fruits));
        System.out.println("  LinkedHashSet → " + new LinkedHashSet<>(fruits));
        System.out.println("  TreeSet       → " + new TreeSet<>(fruits));

        // ② add의 반환값 = "새로 들어갔나"
        Set<String> seen = new HashSet<>();
        StringBuilder dup = new StringBuilder();
        for (String w : "to be or not to be".split(" ")) if (!seen.add(w)) dup.append(w).append(' ');
        System.out.println("② 두 번째로 나온 단어: " + dup.toString().trim() + " / 집합 " + seen.size() + "개");

        // ③ 속은 Map — 값 자리에 PRESENT 더미
        for (Set<String> s : List.<Set<String>>of(new HashSet<>(fruits), new LinkedHashSet<>(fruits), new TreeSet<>(fruits))) {
            Object m = field(s, s instanceof TreeSet ? "m" : "map");
            Map<?, ?> map = (Map<?, ?>) m;
            Object present = field(null, s instanceof TreeSet ? TreeSet.class : HashSet.class, "PRESENT");
            Object v = map.get("apple");
            System.out.println("③ " + s.getClass().getSimpleName() + " 속 → " + m.getClass().getSimpleName()
                    + ", 값 = " + v.getClass().getName() + (v == present ? " (" + (s instanceof TreeSet ? "TreeSet" : "HashSet") + ".PRESENT)" : ""));
        }

        // ④ LinkedHashSet: 다시 add는 순서 유지, 21의 addFirst/addLast는 위치 이동
        LinkedHashSet<String> lhs = new LinkedHashSet<>(List.of("A", "B", "C"));
        lhs.add("A");
        String afterAdd = lhs.toString();
        lhs.addLast("A");
        String afterAddLast = lhs.toString();
        lhs.addFirst("C");
        System.out.println("④ add(A) → " + afterAdd + " / addLast(A) → " + afterAddLast + " / addFirst(C) → " + lhs);

        // ⑤ TreeSet = NavigableSet: 범위·가장 가까운 값
        TreeSet<Integer> scores = new TreeSet<>(List.of(55, 62, 70, 78, 85, 91, 98));
        System.out.println("⑤ floor(75)=" + scores.floor(75) + " ceiling(75)=" + scores.ceiling(75)
                + " lower(70)=" + scores.lower(70) + " higher(70)=" + scores.higher(70));
        System.out.println("  headSet(70)=" + scores.headSet(70) + " tailSet(90)=" + scores.tailSet(90)
                + " subSet(60,true,80,true)=" + scores.subSet(60, true, 80, true));
        System.out.println("  descendingSet=" + scores.descendingSet() + " pollFirst=" + scores.pollFirst() + " → " + scores);
        SortedSet<Integer> low = scores.headSet(70);
        scores.add(60);
        System.out.println("  headSet(70)은 뷰: 원본에 60 추가 → " + low + " / 뷰에 99 추가 → " + attempt(() -> low.add(99)));

        // ⑥ Set의 equals는 구현체와 무관, 집합 연산
        Set<Integer> h = new HashSet<>(List.of(1, 2, 3)), t = new TreeSet<>(List.of(3, 2, 1));
        System.out.println("⑥ HashSet.equals(TreeSet)=" + h.equals(t) + " hashCode " + h.hashCode() + "=" + t.hashCode()
                + " / List.of(1,2,3).equals(Set)=" + List.of(1, 2, 3).equals(h));
        Set<Integer> a = Set.of(1, 2, 3, 4), b = Set.of(3, 4, 5);
        Set<Integer> union = new TreeSet<>(a); union.addAll(b);
        Set<Integer> inter = new TreeSet<>(a); inter.retainAll(b);
        Set<Integer> diff = new TreeSet<>(a); diff.removeAll(b);
        System.out.println("  합집합 " + union + " 교집합 " + inter + " 차집합 " + diff + " 부분집합? " + a.containsAll(Set.of(1, 2)));

        // ⑦ null과 중복
        Set<String> hn = new HashSet<>(); hn.add(null);
        System.out.println("⑦ HashSet.add(null) → " + hn + " / TreeSet.add(null) → " + attempt(() -> new TreeSet<String>().add(null))
                + " / Set.of(\"a\",\"a\") → " + attempt(() -> Set.of("a", "a")));

        // ⑧ 가변 원소: 넣은 뒤 바꾸면 집합이 깨져요
        Set<List<Integer>> sl = new HashSet<>();
        List<Integer> key = new ArrayList<>(List.of(1, 2));
        sl.add(key);
        key.add(3);
        System.out.println("⑧ 넣은 뒤 리스트를 고치면 contains=" + sl.contains(key) + ", 다시 add=" + sl.add(key) + ", size=" + sl.size() + " " + sl);

        // ⑨ removeAll의 결과가 "크기"에 따라 달라지는 경우 — 같음의 기준이 다른 두 집합
        for (List<String> arg : List.of(List.of("A"), List.of("A", "X", "Y", "Z"))) {
            Set<String> abc = new HashSet<>(List.of("a", "b", "c"));
            Set<String> ci = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            ci.addAll(arg);
            abc.removeAll(ci);
            System.out.println("⑨ {a,b,c}.removeAll(대소문자 무시 TreeSet " + ci + ") → " + new TreeSet<>(abc));
        }
    }

    static Object field(Object target, String name) throws Exception { return field(target, target.getClass(), name); }

    static Object field(Object target, Class<?> c, String name) throws Exception {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try { Field f = k.getDeclaredField(name); f.setAccessible(true); return f.get(target); }
            catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName() + (e.getMessage() != null ? ": " + e.getMessage() : ""); }
    }
}

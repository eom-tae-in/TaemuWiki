import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** fail-fast 반복자: 반복 중 '구조 변경'을 감지하면 ConcurrentModificationException */
public class FailFast {
    static String cme(Runnable r) {
        try { r.run(); return "예외 없음"; }
        catch (ConcurrentModificationException e) {
            StackTraceElement top = e.getStackTrace()[0];
            return "ConcurrentModificationException @ " + top.getClassName().replace("java.util.", "") + "." + top.getMethodName();
        }
    }
    public static void main(String[] args) {
        // ① for-each 안에서 리스트를 직접 지우기
        List<String> a = new ArrayList<>(List.of("가", "나", "다", "라"));
        System.out.println("① for-each 중 list.remove(\"가\") → " + cme(() -> { for (String s : a) if (s.equals("가")) a.remove(s); }));

        // ② 뒤에서 두 번째를 지우면? — 예외 없이 루프가 끝나 버린다
        List<String> b = new ArrayList<>(List.of("가", "나", "다", "라"));
        List<String> seen = new ArrayList<>();
        System.out.println("② for-each 중 list.remove(\"다\") → " + cme(() -> { for (String s : b) { seen.add(s); if (s.equals("다")) b.remove(s); } })
                + ", 본 원소 " + seen + ", 남은 리스트 " + b);

        // ③ set은 구조 변경이 아니다
        List<String> c = new ArrayList<>(List.of("가", "나", "다"));
        System.out.println("③ for-each 중 list.set(0, \"A\") → " + cme(() -> { for (String s : c) c.set(0, "A"); }) + " " + c);

        // ④ HashMap: 있는 키의 값 바꾸기는 OK, 새 키 넣기는 감지
        Map<String, Integer> m = new HashMap<>(Map.of("사과", 1, "배", 2));
        System.out.println("④ keySet 반복 중 put(있는 키) → " + cme(() -> { for (String k : m.keySet()) m.put(k, 0); })
                + " / put(새 키) → " + cme(() -> { for (String k : m.keySet()) m.put(k + "!", 9); }));

        // ⑤ forEach(람다) 안에서 고치기
        List<Integer> d = new ArrayList<>(List.of(1, 2, 3));
        System.out.println("⑤ list.forEach 안에서 add → " + cme(() -> d.forEach(x -> { if (x == 1) d.add(99); })) + ", 리스트 " + d);

        // ⑥ 부모를 바꾸면 subList가 무효가 된다
        List<Integer> e = new ArrayList<>(List.of(0, 1, 2, 3, 4));
        List<Integer> view = e.subList(1, 3);
        e.add(5);
        System.out.println("⑥ 부모에 add 후 subList.size() → " + cme(() -> view.size()));

        // ⑦ computeIfAbsent 안에서 같은 맵을 고치기(재귀 메모이제이션)
        Map<Integer, Long> memo = new HashMap<>();
        System.out.println("⑦ 재귀 computeIfAbsent(fib) → " + cme(() -> fib(30, memo)));

        // ⑧ 반복자의 remove, removeIf는 안전
        List<String> f = new ArrayList<>(List.of("가", "나", "다", "라"));
        for (Iterator<String> it = f.iterator(); it.hasNext(); ) if (it.next().equals("가")) it.remove();
        f.removeIf(s -> s.equals("라"));
        System.out.println("⑧ iterator.remove·removeIf → " + f);

        // ⑨ CopyOnWriteArrayList: 반복자는 스냅숏이라 예외 없음
        List<String> g = new CopyOnWriteArrayList<>(List.of("가", "나"));
        List<String> gSeen = new ArrayList<>();
        System.out.println("⑨ CopyOnWriteArrayList 반복 중 add → " + cme(() -> { for (String s : g) { gSeen.add(s); g.add(s + "'"); } })
                + ", 본 원소 " + gSeen + ", 리스트 " + g);
    }
    static long fib(int n, Map<Integer, Long> memo) {
        if (n < 2) return n;
        return memo.computeIfAbsent(n, k -> fib(k - 1, memo) + fib(k - 2, memo));
    }
}

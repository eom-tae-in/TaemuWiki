import java.util.*;

/** 16-05 퀴즈 2 — 출력을 예측해 보세요. (동시 표시 도중 프로그램이 참조를 바꾸는 장면을 흉내 낸 장난감) */
public class Quiz {
    static Map<String, List<String>> g = new LinkedHashMap<>();
    static Set<String> black = new LinkedHashSet<>(), grey = new LinkedHashSet<>();
    static Deque<String> work = new ArrayDeque<>();
    static String mode;

    static void shade(String o) { if (o != null && !black.contains(o) && grey.add(o)) work.add(o); }
    static void step() { String o = work.poll(); for (String c : g.get(o)) shade(c); grey.remove(o); black.add(o); }

    static void write(String obj, int i, String val) {             // 프로그램의 참조 대입 (+ 쓰기 장벽)
        String old = g.get(obj).get(i);
        if (mode.equals("SATB")) shade(old);                        // 덮어쓰이는 옛 값을 회색으로
        if (mode.equals("IU") && black.contains(obj)) shade(val);   // 검은 객체에 새로 넣는 값을 회색으로
        g.get(obj).set(i, val);
    }

    static String run(String m) {
        mode = m; g.clear(); black.clear(); grey.clear(); work.clear();
        g.put("R", new ArrayList<>(List.of("A")));
        g.put("A", new ArrayList<>(Arrays.asList("B", null)));
        g.put("B", new ArrayList<>(List.of("C", "X")));
        g.put("C", new ArrayList<>());
        g.put("X", new ArrayList<>());
        shade("R"); step(); step();              // R과 A는 검은색, B는 회색 — 여기서 표시가 잠깐 멈추고 프로그램이 돈다
        write("A", 1, g.get("B").get(0));        // A.f1 = B.f0   (A가 C를 가리킴)
        write("B", 0, null);                     // B.f0 = null
        write("B", 1, null);                     // B.f1 = null   (X는 이제 아무도 안 가리킴)
        while (!work.isEmpty()) step();          // 표시 마저 하기
        List<String> white = new ArrayList<>();
        for (String o : g.keySet()) if (!black.contains(o)) white.add(o);
        return m + " " + white;
    }

    public static void main(String[] args) {
        System.out.println(run("NONE"));
        System.out.println(run("SATB"));
        System.out.println(run("IU"));
    }
}

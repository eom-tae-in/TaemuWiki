import java.util.*;

/** 두 요청의 읽기와 결정을 가능한 모든 순서로 늘어놓고 성공자를 세는 모형. 스레드는 쓰지 않아요. */
public class SixOrders {
    // #region replay
    /** order는 "A읽기 B읽기 A결정 B결정"처럼 적은 한 가지 순서예요. */
    static int winners(List<String> order, boolean cas) {
        boolean free = true;                          // 자전거가 비어 있나
        var seen = new HashMap<Character, Boolean>(); // 각자 읽어 둔 값
        int winners = 0;
        for (String step : order) {
            char who = step.charAt(0);
            if (step.endsWith("읽기")) { seen.put(who, free); continue; }
            boolean ok = cas ? seen.get(who) && free  // 결정하는 순간의 값도 확인
                             : seen.get(who);         // 아까 읽은 값만 믿음
            if (ok) { free = false; winners++; }
        }
        return winners;
    }
    // #endregion

    // #region orders
    /** 각자의 읽기는 자기 결정보다 앞이라는 조건만 지키며 모든 순서를 만들어요. */
    static void orders(List<String> made, int a, int b, List<List<String>> out) {
        String[] steps = {"읽기", "결정"};
        if (a == 2 && b == 2) { out.add(List.copyOf(made)); return; }
        if (a < 2) { made.add("A" + steps[a]); orders(made, a + 1, b, out); made.removeLast(); }
        if (b < 2) { made.add("B" + steps[b]); orders(made, a, b + 1, out); made.removeLast(); }
    }
    // #endregion

    public static void main(String[] args) {
        var all = new ArrayList<List<String>>();
        orders(new ArrayList<>(), 0, 0, all);
        int bad = 0, badCas = 0;
        System.out.println("순서                             무조건 쓰기   CAS");
        for (var order : all) {
            int plain = winners(order, false), cas = winners(order, true);
            if (plain > 1) bad++;
            if (cas > 1) badCas++;
            System.out.printf("%s  %d명 %s       %d명%n", String.join(" → ", order),
                    plain, plain > 1 ? "✕" : " ", cas);
        }
        System.out.printf("두 명이 성공한 순서: 무조건 쓰기 %d/%d, CAS %d/%d%n",
                bad, all.size(), badCas, all.size());
        if (all.size() != 6 || bad != 4 || badCas != 0) throw new AssertionError("모형이 달라졌어요");
    }
}

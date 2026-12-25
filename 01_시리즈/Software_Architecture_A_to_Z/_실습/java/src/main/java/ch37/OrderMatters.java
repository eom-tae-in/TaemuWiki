package ch37;

import static kit.Kit.*;

import java.util.*;

/** 같은 변경 셋을 여섯 차례로 모두 섞어요. 규칙이 늘면 마지막 값이 달라질까요? */
public class OrderMatters {
    //#region rules
    /** 겹치지 않게 모두 더하기만 해요. */
    static int justAdd(int balance, List<Integer> changes) {
        for (int c : changes) balance += c;
        return balance;
    }
    /** 쓰려는데 모자라면 거절해요. */
    static int noDebt(int balance, List<Integer> changes) {
        for (int c : changes) if (balance + c >= 0) balance += c;
        return balance;
    }
    /** 거기에 더해, 하루에 400점까지만 받아요. */
    static int dailyLimit(int balance, List<Integer> changes) {
        int got = 0;
        for (int c : changes) {
            if (balance + c < 0 || c > 0 && got + c > 400) continue;
            if (c > 0) got += c;
            balance += c;
        }
        return balance;
    }
    //#endregion
    static List<List<Integer>> orders(List<Integer> xs) { if (xs.isEmpty()) return List.of(List.of()); var out = new ArrayList<List<Integer>>(); for (int i = 0; i < xs.size(); i++) { var rest = new ArrayList<>(xs); int x = rest.remove(i); for (var o : orders(rest)) { var n = new ArrayList<Integer>(); n.add(x); n.addAll(o); out.add(n); } } return out; }
    interface Rule { int end(int balance, List<Integer> changes); }

    public static void main(String[] args) {
        int[] w = {30}; row(w, "규칙", "100점에서 +200, +300, -400을 여섯 차례로");
        Map<String, Rule> rules = new LinkedHashMap<>(); rules.put("더하기만", OrderMatters::justAdd); rules.put("모자라면 거절", OrderMatters::noDebt); rules.put("그리고 하루 400점까지", OrderMatters::dailyLimit);
        rules.forEach((name, rule) -> { var ends = new TreeMap<Integer, Integer>(); for (var o : orders(List.of(200, 300, -400))) ends.merge(rule.end(100, o), 1, Integer::sum); var s = new StringJoiner(", "); ends.forEach((k, n) -> s.add(k + "점 " + n + "가지")); row(w, name, s); });
    }
}

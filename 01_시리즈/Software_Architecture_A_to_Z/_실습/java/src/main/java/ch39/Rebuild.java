package ch39;

import static kit.Kit.*;

import java.util.*;

/** 원장의 지급 세 건으로 조회 화면을 다시 만들어요. 같은 처리기가 알림도 보내고 있었어요. */
public class Rebuild {
    record Paid(long position, String tenant, String rider, int points) { }
    static final List<Paid> LEDGER = List.of(new Paid(1, "A", "U1", 200), new Paid(2, "B", "U1", 300), new Paid(3, "A", "U1", 300));
    static int pushes, posts; static Map<String, Integer> view;

    //#region mixed
    /** 바깥에 하는 일. 알림도 보내고, 첫 이용이면 축하 점수도 줘요. */
    interface Outside { void push(Paid p); void welcomeBonus(Paid p); }

    /** 화면을 만드는 일과 바깥에 하는 일이 한 메서드에 있어요. */
    static void onPaid(Paid p, Outside outside) {
        String who = p.tenant() + "·" + p.rider();
        boolean first = view.putIfAbsent(who, 1000) == null;
        view.merge(who, p.points(), Integer::sum);
        outside.push(p);
        if (first) outside.welcomeBonus(p);
    }
    //#endregion
    //#region pure
    /** 화면만 만들어요. 바깥을 부를 방법이 아예 없어요. */
    static void project(Paid p) {
        view.merge(p.tenant() + "·" + p.rider(), p.points(),
                Integer::sum);
    }
    /** 다시 만들 때 끼우는 것. 부르면 바로 멈춰요. */
    static final Outside FORBIDDEN = new Outside() {
        public void push(Paid p) { stop("알림"); }
        public void welcomeBonus(Paid p) { stop("지급"); }
        void stop(String what) {
            throw new IllegalStateException("다시 만드는 중에 " + what + "을 부름");
        }
    };
    //#endregion
    static final Outside REAL = new Outside() { public void push(Paid p) { pushes++; } public void welcomeBonus(Paid p) { posts++; } };
    static void show(int[] w, String how, String end) { row(w, how, pushes + "건", posts + "건", view.isEmpty() ? "없음" : view.toString(), end); }

    public static void main(String[] args) {
        int[] w = {27, 7, 7, 25}; row(w, "다시 만드는 방법", "알림", "지급", "새 화면", "끝");
        view = new TreeMap<>(); LEDGER.forEach(p -> onPaid(p, REAL)); show(w, "평소 처리기를 그대로 돌림", "성공");
        pushes = posts = 0; view = new TreeMap<>(); String end = attempt(() -> { LEDGER.forEach(p -> onPaid(p, FORBIDDEN)); return "성공"; }).replace("IllegalStateException: 다시 만드는 중에 ", ""); show(w, "바깥을 막고 돌림", end);
        pushes = posts = 0; view = new TreeMap<>(Map.of("A·U1", 1000, "B·U1", 1000)); LEDGER.forEach(Rebuild::project); show(w, "화면만 만드는 코드로 돌림", "성공");
    }
}

package ch36;

import static kit.Kit.*;

import java.util.*;

/** 방금 반납한 사람이 내역을 열었어요. 조회용 표는 아직 못 따라왔어요. */
public class JustReturned {
    record Change(long position, String rental, String state) { }
    static final List<Change> outbox = new ArrayList<>();                          // 대여가 남긴 변경
    static final Map<String, String> view = new TreeMap<>(); static long applied;  // 조회용 표와 따라온 위치
    static long close(String rental) { long p = outbox.size() + 1; outbox.add(new Change(p, rental, "반납됨")); return p; }
    static void follow() { for (var c : outbox) if (c.position() > applied) { view.put(c.rental(), c.state()); applied = c.position(); } }

    //#region ask
    /** 화면은 "내가 방금 쓴 위치"를 함께 물어요. */
    static String history(long atLeast) {
        if (applied >= atLeast) return view.toString();
        return view + " · 방금 한 일을 반영하고 있어요";
    }
    //#endregion

    public static void main(String[] args) {
        view.put("R1", "타는 중");
        long mine = close("R1");                   // 반납의 답에 위치 1이 들어 있어요
        int[] w = {30}; row(w, "언제, 어떻게 물었나", "화면");
        row(w, "반납 직후, 그냥", history(0));
        row(w, "반납 직후, 위치 " + mine + "을 들고", history(mine));
        follow();
        row(w, "따라온 뒤, 위치 " + mine + "을 들고", history(mine));
    }
}

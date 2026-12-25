package ch32;

import static kit.Kit.*;

import java.util.ArrayDeque;
import java.util.Queue;

/** 직접 부르기, 얇은 알림, 사실을 담은 이벤트. 한쪽을 꺼 보며 무엇이 남아 있는지 세요. */
public class ThinOrFat {
    static boolean rentalUp, rewardsUp, returned, paid; static int askedBack; static String gotTime;
    static final Queue<String> queue = new ArrayDeque<>(); static String closedAt = "14:59:59.999";

    //#region direct
    /** 직접 부르기: 보상이 답해야 반납이 끝나요. */
    static void returnByCall() {
        if (!rewardsUp) throw new IllegalStateException("보상이 답하지 않음");
        paid = true; gotTime = closedAt;
        returned = true;
    }
    //#endregion
    //#region thin
    /** 얇은 알림: 번호만 와요. 나머지는 대여에 다시 물어요. */
    static void onThin(String message) {
        if (!rentalUp) return;                 // 다시 물을 곳이 없어 못 해요
        askedBack++; gotTime = closedAt;       // 지금의 값이 와요
        paid = true; queue.remove();
    }
    //#endregion
    //#region fat
    /** 사실을 담은 이벤트: 받은 것만으로 점수를 정해요. */
    static void onFat(String message) {
        gotTime = message.split(" ")[1];       // 그때의 값이 와요
        paid = true; queue.remove();
    }
    //#endregion

    static void tellAll(boolean fat) { returned = true; queue.add(fat ? "R1 " + closedAt : "R1"); }
    static void work(boolean fat) { if (rewardsUp && !queue.isEmpty()) { if (fat) onFat(queue.peek()); else onThin(queue.peek()); } }

    /** 0 직접 부르기, 1 얇은 알림, 2 사실을 담음. */
    static void go(int style) { returned = paid = false; askedBack = 0; gotTime = "-"; queue.clear(); closedAt = "14:59:59.999"; try { if (style == 0) returnByCall(); else tellAll(style == 2); } catch (IllegalStateException e) { return; } }

    public static void main(String[] args) {
        String[] names = {"직접 부르기", "얇은 알림(번호만)", "사실을 담은 이벤트"};
        int[] w = {20, 20, 20, 8, 16}; row(w, "방법", "보상 멈춤: 반납", "대여 멈춤: 지급", "되묻기", "늦게 읽은 시각");
        for (int s = 0; s < 3; s++) {
            rentalUp = true; rewardsUp = false; go(s); String a = returned ? "됨" : "안 됨";
            rewardsUp = true; go(s); int style = s; boolean before = paid; if (s > 0) { rentalUp = false; work(s == 2); } String b = s == 0 ? "반납 자체가 없음" : paid ? "됨" : "안 됨. 기다림"; rentalUp = true;
            go(s); if (s > 0) work(style == 2); int asked = askedBack;
            go(s); if (s > 0) { closedAt = "15:00:01.000"; work(style == 2); } String t = gotTime.equals("14:59:59.999") ? "그때의 값" : "바뀐 뒤의 값";
            row(w, names[s], a, b, asked + "번", t);
        }
    }
}

package ch29;

import static kit.Kit.*;

/** 답을 기억해 두고 다시 쓰면 묻는 횟수는 줄고 틀린 승인은 늘어요. 시계는 숫자로 흉내 내요. */
public class HowOld {
    //#region cache
    record Answer(boolean open, int asOf) { }     // 답과 함께 "언제의 답인지"

    static Answer ask(Answer kept, int now, int keepSeconds) {
        if (kept != null && now - kept.asOf() < keepSeconds) return kept;
        calls++;
        return new Answer(now < STOPPED_AT, now); // 지역 업무에 물어요
    }
    //#endregion
    static final int STOPPED_AT = 103, SECONDS = 600; static int calls;

    public static void main(String[] args) {
        say("10분 동안 1초에 한 명씩 대여해요. 103초에 지역이 정지돼요."); say("");
        int[] w = {18, 14, 22, 20}; row(w, "답을 기억하는 시간", "  물은 횟수", "  정지 뒤 잘못 승인", "  가장 오래된 답");
        for (int keep : new int[]{0, 5, 30, 300}) {
            calls = 0; int wrong = 0, oldest = 0; Answer kept = null;
            for (int now = 0; now < SECONDS; now++) { kept = ask(kept, now, keep); if (kept.open()) { if (now >= STOPPED_AT) wrong++; } oldest = Math.max(oldest, now - kept.asOf()); }
            row(w, keep == 0 ? "매번 물음" : keep + "초", "  " + calls + "번", "  " + wrong + "명", "  " + oldest + "초 전");
        }
    }
}

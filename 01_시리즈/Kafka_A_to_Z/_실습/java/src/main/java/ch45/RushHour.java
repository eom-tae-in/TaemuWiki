package ch45;

import static lab.Lab.*;

/** 하루의 유입을 가정하고 1분씩 계산해요. 평균에 맞춘 처리량이 출근 시간에 얼마나 밀리는지 봐요. 재어 본 값이 아니에요. */
public class RushHour {
    // #region day
    /** 시각(분)마다 초당 반납 건수. 출근 8~9시와 퇴근 18~19시에 몰려요. */
    static int inflow(int minute) {
        int hour = minute / 60;
        if (hour == 8 || hour == 18) return 360;
        if (hour >= 7 && hour < 22) return 120;
        return 20;
    }
    // #endregion

    static String clock(int minute) { return "%02d:%02d".formatted(minute / 60, minute % 60); }

    public static void main(String[] args) {
        double all = 0; for (int m = 0; m < 1440; m++) all += inflow(m) * 60;
        say("하루 %,.0f건, 평균 %.0f건/초, 가장 많을 때 360건/초%n", all, all / 86400);
        say("%s%s%s%s", wide("처리 능력", 14), wide("가장 많이 밀림", 18), wide("가장 오래 기다림", 19), "아침에 다 풀린 때");
        for (int out : new int[] {110, 200, 240, 300, 360}) {
            double backlog = 0, peak = 0, wait = 0; String cured = null; boolean late = false;
            for (int m = 0; m < 1440; m++) {
                backlog = Math.max(0, backlog + (inflow(m) - out) * 60);
                peak = Math.max(peak, backlog); wait = Math.max(wait, backlog / out);
                if (m >= 480) { if (backlog > 0) late = true; else if (cured == null) cured = clock(m + 1); }
            }
            say("%s%s%s%s", wide(out + "건/초", 14), wide(peak == 0 ? "없음" : "%,.0f건".formatted(peak), 18), wide(wait == 0 ? "없음" : "%.0f분".formatted(wait / 60), 19), !late ? "안 밀림" : cured == null ? "그날 안에 안 풀림" : cured);
        }
    }
}

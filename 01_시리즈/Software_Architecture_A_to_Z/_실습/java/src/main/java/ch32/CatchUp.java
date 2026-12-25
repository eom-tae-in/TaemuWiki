package ch32;

import static kit.Kit.*;

import java.util.ArrayDeque;

/** 보상이 5분 멈췄다가 살아나요. 반납은 안 멈추지만 포인트는 늦어요. 시계는 숫자로 흉내 내요. */
public class CatchUp {
    public static void main(String[] args) {
        say("반납은 1초에 1건. 보상은 60초부터 360초까지 멈춰요."); say("");
        int[] w = {22, 18, 24, 20}; row(w, "보상이 1초에 하는 일", "가장 많이 쌓인 일", "가장 오래 기다린 사람", "다 따라잡은 때");
        for (double speed : new double[]{1.1, 2, 3, 5}) {
            var waiting = new ArrayDeque<Integer>(); int most = 0, longest = 0, done = -1; double can = 0;
            for (int t = 0; t < 7200; t++) {
                waiting.add(t); boolean up = t < 60 || t >= 360;
                //#region work
                can = up ? Math.min(can + speed, speed + 1) : 0;   // 이번 초에 할 수 있는 만큼
                while (can >= 1 && !waiting.isEmpty()) {
                    longest = Math.max(longest, t - waiting.remove());
                    can--;
                }
                //#endregion
                most = Math.max(most, waiting.size()); if (t > 360 && done < 0 && waiting.isEmpty()) done = t - 360;
            }
            row(w, speed == 1.1 ? "1.1건" : (int) speed + "건", most + "건", longest + "초", done < 0 ? "2시간 안에 못 함" : "살아나고 " + done + "초 뒤");
        }
    }
}

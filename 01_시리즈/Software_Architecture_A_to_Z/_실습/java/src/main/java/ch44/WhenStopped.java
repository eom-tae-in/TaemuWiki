package ch44;

import static kit.Kit.*;

/** 정지된 순간에 이미 있던 대여를 어떻게 할지. 업무가 정한 규칙이에요(가정). */
public class WhenStopped {
    enum State { 새_부탁, 확보함, 여는_중, 타는_중, 반납됨 }
    //#region rule
    static String onStop(State now) {
        return switch (now) {
            case 새_부탁 -> "거절하고 까닭을 알려요";
            case 확보함 -> "취소하고 자전거를 놓아줘요";
            case 여는_중 -> "자물쇠의 답을 기다려요. 열렸으면 타게 둬요";
            case 타는_중 -> "그대로 타요. 반납도 평소처럼 받아요";
            case 반납됨 -> "아무것도 안 해요. 보상도 그대로예요";
        };
    }
    //#endregion
    public static void main(String[] args) { int[] w = {16}; row(w, "정지된 순간", "하는 일"); for (var s : State.values()) row(w, s.name().replace('_', ' '), onStop(s)); }
}

package ch42;

import static kit.Kit.*;

/** 앱, 대여, 보상, DB가 차례로 불러요. DB가 멈췄을 때 이용자 한 명의 요청이 DB를 몇 번 두드리나요? */
public class RetryStorm {
    static int knocks;
    static void db() { knocks++; throw new IllegalStateException("DB가 바빠요"); }

    //#region retry
    /** tries번까지 해 봐요. */
    static void retry(int tries, Runnable next) {
        for (int i = 1; ; i++) {
            try { next.run(); return; }
            catch (IllegalStateException e) { if (i == tries) throw e; }
        }
    }
    static void request(int app, int rental, int rewards) {
        retry(app, () -> retry(rental, () -> retry(rewards, () -> db())));
    }
    //#endregion
    static void show(int[] w, String name, int a, int b, int c) { knocks = 0; try { request(a, b, c); } catch (IllegalStateException e) { } row(w, name, knocks + "번"); }
    public static void main(String[] args) {
        int[] w = {44}; row(w, "다시 하는 곳", "이용자 한 명이 DB를 두드린 횟수");
        show(w, "아무도 다시 안 함", 1, 1, 1); show(w, "DB 바로 위(보상)에서만 세 번까지", 1, 1, 3); show(w, "앱, 대여, 보상이 모두 세 번까지", 3, 3, 3); show(w, "셋 모두 다섯 번까지", 5, 5, 5);
    }
}

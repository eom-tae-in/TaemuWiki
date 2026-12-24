package study.answers;

import java.util.*;
import java.util.function.IntPredicate;

/** 연습문제 30. 안내 메일이 300ms에 한 통, 900ms에 또 한 통 나가요. 어느 기다림이 두 통을 알아챌까요? */
public class WaitRules {
    static int sent(int ms) { return ms >= 900 ? 2 : ms >= 300 ? 1 : 0; }           // 결함: 두 통이 나가요
    static boolean done(int ms) { return ms >= 900; }                               // 일이 모두 끝난 때

    public static void main(String[] args) {
        report("200ms 자고 한 번", 200);
        report("500ms 자고 한 번", 500);
        report("2,000ms 자고 한 번", 2_000);
        report("한 통이 될 때까지", first(ms -> sent(ms) == 1));
        report("한 통이 500ms 이어질 때까지", first(ms -> ms >= 500 && sent(ms - 500) == 1 && sent(ms) == 1));
        report("한 통이 700ms 이어질 때까지", first(ms -> ms >= 700 && sent(ms - 700) == 1 && sent(ms) == 1));
        report("일이 끝날 때까지", first(WaitRules::done));
    }
    static int first(IntPredicate ok) { for (int ms = 0; ms <= 5_000; ms += 50) if (ok.test(ms)) return ms; return -1; }
    static void report(String how, int at) {
        System.out.println(how + ": " + (at < 0 ? "5초 동안 안 됨, 실패" : at + "ms에 " + sent(at) + "통, " + (sent(at) == 1 ? "통과" : "실패")));
    }
}

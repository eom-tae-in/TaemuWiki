package ch33;

import static lab.Lab.*;

import java.util.*;

/** U1의 옛 명령 C1(세대 8)이 어딘가에 남아 있는데 자전거는 U2에게 넘어갔어요. 자물쇠가 무엇을 확인하느냐에 따라 달라져요. 시간은 숫자로만 흘러요. */
public class Lease {
    record Command(String id, long gen, int until) {}                 // until: 이때까지만 유효(초)
    static final Command C1 = new Command("C1", 8, 10), C2 = new Command("C2", 10, 50);

    static class Lock {
        final Set<String> checks; int clock = 0;                      // clock: 자물쇠 시계가 틀린 만큼
        long gen; String last = ""; boolean synced = true;
        Lock(String... checks) { this.checks = Set.of(checks); }
        // #region accept
        String accept(Command c, int now) {
            if (checks.contains("부팅") && !synced) return "거절(맞추기 전)";
            if (checks.contains("기한") && now + clock > c.until) return "거절(기한 지남)";
            if (checks.contains("세대")) {
                if (c.gen < gen) return "거절(지난 세대)";
                if (c.gen == gen) return c.id.equals(last) ? "이미 했음" : "거절(충돌)";
            }
            gen = c.gen; last = c.id;       // 움직이기 전에 꺼져도 남는 곳에 적어요
            return "열림";
        }
        // #endregion
        void reboot() { gen = 0; last = ""; synced = false; }         // 기억이 메모리에만 있었어요
    }
    /** 세 장면. C1은 U1의 옛 명령, C2는 U2의 새 명령이에요. C1이 자물쇠에 닿았을 때의 답을 봐요. */
    static String late(Lock l) { l.accept(C2, 20); return l.accept(C1, 40); }              // C2가 먼저 닿고 C1이 나중에
    static String early(Lock l) { return l.accept(C1, 40); }                                // C2는 아직 안 닿음
    static String forgot(Lock l) { l.accept(C2, 20); l.reboot(); return l.accept(C1, 40); } // C2 뒤에 꺼졌다 켜짐

    public static void main(String[] a) {
        say("옛 명령 C1이 닿으면   %s%s%s", pad("C2보다 늦게", 20), pad("C2보다 먼저", 20), "C2 뒤 꺼졌다 켜짐");
        for (String[] rule : new String[][] {{}, {"세대"}, {"세대", "기한"}, {"세대", "기한", "부팅"}})
            say("%s%s%s%s", pad(rule.length == 0 ? "확인 없음" : String.join(" + ", rule), 22), pad(late(new Lock(rule)), 20), pad(early(new Lock(rule)), 20), forgot(new Lock(rule)));
        var same = new Lock("세대"); same.accept(C2, 20);
        say("%n세대 10에서 C2를 또 보내면 %s, 번호가 다른 X를 보내면 %s", same.accept(C2, 21), same.accept(new Command("X", 10, 50), 22));
        var slow = new Lock("세대", "기한"); slow.clock = -35;
        say("시계가 35초 늦은 자물쇠에 기한이 지난 C1: %s", early(slow));
        int last = 0; for (int error = -5; error <= 5; error++) for (int t = 0; t <= 60; t++) { var l = new Lock("세대", "기한"); l.clock = error; if (l.accept(C1, t).equals("열림")) last = Math.max(last, t); }
        say("기한 10초, 시계 오차 5초 안이면 C1이 마지막으로 열린 때: %d초", last);
    }
}

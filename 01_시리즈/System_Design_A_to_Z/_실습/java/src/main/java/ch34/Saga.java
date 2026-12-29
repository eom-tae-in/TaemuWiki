package ch34;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.*;

/** 대여 하나에 회사 셋이 끼어요. 자전거(우리 DB), 요금 승인(결제사), 잠금 해제(자물쇠). */
public class Saga {
    static class Crash extends RuntimeException {}
    /** 바깥 회사. 우리 프로그램이 꺼져도 한 일은 남아요. 키가 있으면 같은 부탁을 한 번만 해요. */
    static class Outside {
        final boolean keys; final Set<String> seen = new HashSet<>(); int approvals, releases, opens; int calls, crashAt = -1;
        final Set<Integer> badCard = new HashSet<>(), jammed = new HashSet<>();
        Outside(boolean keys) { this.keys = keys; }
        void maybeCrash() { if (++calls == crashAt) throw new Crash(); }                // 부르기 직전과 직후마다 한 번씩
        boolean once(String key) { return seen.add(key) || !keys; }
        boolean approve(int r) { maybeCrash(); boolean ok = !badCard.contains(r); if (ok && once("승인" + r)) approvals++; maybeCrash(); return ok; }
        void release(int r) { maybeCrash(); if (once("해제" + r)) releases++; maybeCrash(); }
        boolean open(int r) { maybeCrash(); boolean ok = !jammed.contains(r); if (ok && once("열기" + r)) opens++; maybeCrash(); return ok; }
    }
    // #region run
    /** 어디까지 했는지 DB에 적으며 한 걸음씩. 꺼졌다 켜져도 적힌 곳부터 이어요. */
    static void run(Connection c, Outside out, int ride) throws Exception {
        while (true) {
            String at = one(c, "SELECT at FROM saga WHERE ride = ?", ride);
            String next = switch (at) {
                case "HELD"      -> out.approve(ride) ? "APPROVED" : "UNDO_HOLD";
                case "APPROVED"  -> out.open(ride) ? "OPENED" : "UNDO_PAY";
                case "UNDO_PAY"  -> { out.release(ride); yield "UNDO_HOLD"; }
                case "UNDO_HOLD" -> "CANCELLED";       // 자전거를 풀어요
                default -> null;                       // OPENED, CANCELLED: 끝
            };
            if (next == null) return;
            write(c, "UPDATE saga SET at = ? WHERE ride = ? AND at = ?",
                next, ride, at);
        }
    }
    // #endregion
    static void start(Connection c, int rides) throws Exception {
        script(c, "DROP TABLE IF EXISTS saga; CREATE TABLE saga(ride int PRIMARY KEY, at text NOT NULL); INSERT INTO saga SELECT g, 'HELD' FROM generate_series(1, " + rides + ") g");
    }
    static String states(Connection c) throws Exception { return String.join(", ", rows(c, "SELECT at || ' ' || count(*) FROM saga GROUP BY at ORDER BY at DESC")); }

    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            say("[대여 1,000건. 카드 거절 50건, 자물쇠 고장 30건]");
            for (boolean openFirst : new boolean[] {true, false}) {
                start(c, 1000); var out = new Outside(true); for (int i = 1; i <= 50; i++) out.badCard.add(i); for (int i = 51; i <= 80; i++) out.jammed.add(i);
                if (openFirst) { int free = 0; for (int r = 1; r <= 1000; r++) if (out.open(r) && !out.approve(r)) free++;
                    say("열고 나서 승인받기   열림 %d, 승인 %d → 돈을 못 받고 열린 자전거 %d대", out.opens, out.approvals, free); }
                else { for (int r = 1; r <= 1000; r++) run(c, out, r);
                    say("승인받고 나서 열기   열림 %d, 승인 %d, 승인 취소 %d → 못 받고 열린 자전거 %d대", out.opens, out.approvals, out.releases, out.opens - (out.approvals - out.releases)); }
            }
            say("%n[모든 곳에서 한 번씩 꺼 보기]");
            for (boolean keys : new boolean[] {false, true}) {
                int spots = 0, wrong = 0, unfinished = 0;
                for (int kind = 0; kind < 3; kind++) for (int spot = 1; ; spot++) {                            // 0 정상, 1 카드 거절, 2 자물쇠 고장
                    start(c, 1); var out = new Outside(keys); if (kind == 1) out.badCard.add(1); if (kind == 2) out.jammed.add(1); out.crashAt = spot;
                    boolean crashed = false; try { run(c, out, 1); } catch (Crash e) { crashed = true; run(c, out, 1); }     // 켜지면 처음부터 같은 함수를 불러요
                    if (!crashed) break; spots++;
                    String end = one(c, "SELECT at FROM saga"); if (!Set.of("OPENED", "CANCELLED").contains(end)) unfinished++;
                    int approvals = kind == 1 ? 0 : 1, releases = kind == 2 ? 1 : 0, opens = kind == 0 ? 1 : 0;
                    if (out.approvals != approvals || out.releases != releases || out.opens != opens) wrong++; }
                say("%s꺼진 곳 %d군데, 끝까지 간 것 %d, 바깥에 두 번 부탁이 남은 것 %d", pad(keys ? "같은 키로 다시 부탁" : "키 없이 다시 부탁", 20), spots, spots - unfinished, wrong);
            }
        }
    }
}

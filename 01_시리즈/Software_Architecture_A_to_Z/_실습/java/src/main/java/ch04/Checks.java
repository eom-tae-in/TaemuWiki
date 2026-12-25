package ch04;

import java.time.Instant;
import java.util.HashMap;
import java.util.Objects;

/** 두 판에 같은 확인 여덟 가지. 클래스 하나가 시험 하나예요. */
public class Checks {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z"), BEFORE = CUT.minusMillis(1);
    static void same(Object want, Object got) { if (!Objects.equals(want, got)) throw new AssertionError("기대 " + want + ", 실제 " + got); }
    interface Check extends Runnable { }

    static class One_반납_저장 implements Check { public void run() { var c = new HashMap<String, Instant>(); desk(c, new HashMap<>(), CUT, "S1"); same(CUT, c.get("R1")); } }
    static class One_두_번째는_거절 implements Check { public void run() { var c = new HashMap<String, Instant>(); desk(c, new HashMap<>(), CUT, "S1"); same("이미 반납했어요", desk(c, new HashMap<>(), CUT, "S1")); } }
    static class One_대여소_없음 implements Check { public void run() { try { desk(new HashMap<>(), new HashMap<>(), CUT, null); } catch (IllegalArgumentException e) { return; } throw new AssertionError(); } }
    static class One_자정_전_금액 implements Check { public void run() { var l = new HashMap<String, Integer>(); desk(new HashMap<>(), l, BEFORE, "S1"); same(200, l.get("R1")); } }
    static class One_정각_금액 implements Check { public void run() { var l = new HashMap<String, Integer>(); desk(new HashMap<>(), l, CUT, "S1"); same(300, l.get("R1")); } }
    static class One_문구 implements Check { public void run() { same(true, desk(new HashMap<>(), new HashMap<>(), CUT, "S1").endsWith("점이 쌓여요")); } }
    static class One_다시_문구 implements Check { public void run() { new One_두_번째는_거절().run(); } }
    static class One_전체_차례 implements Check { public void run() { same("반납했어요. 300점이 쌓여요", desk(new HashMap<>(), new HashMap<>(), CUT, "S1")); } }
    static String desk(HashMap<String, Instant> c, HashMap<String, Integer> l, Instant at, String station) { return new ch04.one.ReturnDesk().close("R1", station, at, c, l); }

    static class Split_반납_저장 implements Check { public void run() { var c = new HashMap<String, Instant>(); new ch04.split.ReturnRule().accept("R1", "S1", CUT, c); same(CUT, c.get("R1")); } }
    static class Split_두_번째는_거절 implements Check { public void run() { var c = new HashMap<String, Instant>(); var r = new ch04.split.ReturnRule(); r.accept("R1", "S1", CUT, c); same(false, r.accept("R1", "S1", CUT, c)); } }
    static class Split_대여소_없음 implements Check { public void run() { try { new ch04.split.ReturnRule().accept("R1", null, CUT, new HashMap<>()); } catch (IllegalArgumentException e) { return; } throw new AssertionError(); } }
    static class Split_자정_전_금액 implements Check { public void run() { same(200, new ch04.split.ReturnPoints().of(BEFORE)); } }
    static class Split_정각_금액 implements Check { public void run() { same(300, new ch04.split.ReturnPoints().of(CUT)); } }
    static class Split_문구 implements Check { public void run() { same("반납했어요. 300점이 쌓여요", new ch04.split.ReturnNotice().of(300)); } }
    static class Split_다시_문구 implements Check { public void run() { same("이미 반납했어요", new ch04.split.ReturnNotice().again()); } }
    static class Split_전체_차례 implements Check { public void run() { same("반납했어요. 300점이 쌓여요", new ch04.split.CloseReturn().close("R1", "S1", CUT, new HashMap<>(), new HashMap<>())); } }
}

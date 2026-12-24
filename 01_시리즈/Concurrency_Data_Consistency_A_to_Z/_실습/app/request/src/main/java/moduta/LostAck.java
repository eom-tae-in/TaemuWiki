package moduta;

import static moduta.Each.*;

import java.time.Duration;

/** COMMIT이 지나가는 순간에 연결을 끊어요. 앱이 받은 오류와 DB의 진실을 나란히 적어요. */
class LostAck {
    public static void main(String[] args) throws Exception {
        Each.db(s -> {
            var approver = s.app.getBean(Approver.class);
            for (var cut : new Cable.Cut[]{Cable.Cut.BEFORE_COMMIT, Cable.Cut.AFTER_COMMIT}) {
                s.reset();
                var c = new Approve("A", "U1", "k1", "B17"); String seen;
                Service.Hooks.beforeAttempt = x -> s.cable.cutNext(cut);
                try { approver.attempt(c, 7); throw new AssertionError("실패해야 해요"); }
                catch (RuntimeException e) { seen = e.getClass().getSimpleName() + ", 할 일 " + Failure.of(e); }
                must(s.cable.wasCut(), "끊겼나요"); Service.Hooks.beforeAttempt = x -> { };
                say("%s", cut == Cable.Cut.BEFORE_COMMIT ? "COMMIT이 DB에 닿기 전에 끊김" : "DB는 커밋했는데 답이 오다가 끊김");
                say("  앱이 본 것 : %s", seen);
                say("  DB의 진실  : 자전거 %s, 승인 %d건", s.bike("A", "B17"), s.approvals());
                var again = s.post("A", "U1", "k1", "B17");
                say("  같은 키로 다시: %s → 자전거 %s, 승인 %d건", again.status(), s.bike("A", "B17"), s.approvals());
                must(s.approvals() == 1 && s.bike("A", "B17").equals("HELD·8"), "한 건으로 모여야 해요");
            }
            s.reset();
            // 커밋도 됐고 DB와의 연결도 멀쩡해요. 손님만 먼저 끊었어요
            Service.Hooks.beforeAttempt = x -> Service.pause(400);
            var first = s.post("A", "U1", "k1", "B17", Duration.ofMillis(150)); Service.Hooks.beforeAttempt = x -> { };
            Service.pause(700);
            say("손님이 0.15초만 기다림");
            say("  손님이 본 것: %s", first); say("  DB의 진실  : 자전거 %s, 승인 %d건", s.bike("A", "B17"), s.approvals());
            say("  같은 키로 다시: %s → 자전거 %s, 승인 %d건", s.post("A", "U1", "k1", "B17").status(), s.bike("A", "B17"), s.approvals());
        });
    }
}

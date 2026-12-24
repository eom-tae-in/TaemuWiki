package moduta;

import static moduta.Db.*;

/** 잘 되는 대여, 잠금이 끝내 안 열리는 대여, 도중에 꺼지는 대여. 바깥에 남은 효과를 세어 봐요. */
class RideSaga {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (var c : new String[][]{{"모두 잘 됨", "ok", "-", "RIDING"}, {"잠금이 끝내 안 열림", "stuck", "-", "CANCELLED"}, {"결제한 직후에 꺼짐", "ok", "P-", "RIDING"}, {"환불한 직후에 꺼짐", "stuck", "R-", "CANCELLED"}}) {
                db.run("schema.sql"); db.run("device.sql");
                try (var pay = new Outside("결제", true, true); var lock = new Outside("열림", true, true)) {
                    if (c[1].equals("stuck")) lock.net = Outside.Net.LOSE_COMMAND;
                    var s = new Saga(db, new Outside.Line(pay.url), new Outside.Line(lock.url)); String other = "";
                    if (c[2].equals("-")) {
                        s.start("S1", "B17");
                        if (c[1].equals("stuck")) { s.step("S1"); try { s.start("S2", "B17"); } catch (IllegalStateException e) { other = ". 되돌리기 전에 U2가 빌리려 하면 " + e.getMessage(); } }
                    } else {
                        try (var app = new Child(Saga.class, db.name, pay.url, lock.url, c[2])) { app.hear("꺼짐"); }
                        say("%s: 표에는 %s, 결제사에는 %s", c[0], s.state("S1"), pay.effects);
                    }
                    s.untilDone("S1");
                    say("%s: %s, 결제사 %s, 장치 %s, 자전거 %s%s", c[2].equals("-") ? c[0] : "  새 프로세스가 이어서", s.state("S1"), pay.effects, lock.effects, db.bike("B17"), other);
                    must(s.state("S1").equals(c[3]) && pay.effects.size() == (c[1].equals("ok") ? 1 : 2), c[0]);
                }
            }
        });
    }
}

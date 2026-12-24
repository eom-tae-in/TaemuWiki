package moduta;

import static moduta.Db.*;

/** T20: 장치에 생기는 다섯 가지 상황. 끝 상태와 실제로 열린 횟수가 맞나요? */
class UnlockCases {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            one(db, "보내기 전에 꺼짐", true, Outside.Net.OK, "OPENED", 1);
            one(db, "열렸는데 답이 사라짐", true, Outside.Net.LOSE_REPLY, "OPENED", 1);
            one(db, "명령이 한 번 안 닿음", true, Outside.Net.LOSE_COMMAND, "OPENED", 1);
            one(db, "끝내 안 닿음", true, null, "RELEASED", 0);
            one(db, "그만두려는 순간 늦게 닿음", true, Outside.Net.HOLD, "OPENED", 1);
            one(db, "결과를 못 물어보는 장치", false, Outside.Net.LOSE_REPLY, "ASK_HUMAN", 1);
        });
    }
    static void one(Db db, String name, boolean answers, Outside.Net first, String end, int opened) throws Exception {
        db.run("schema.sql"); db.run("device.sql");
        try (var lock = new Outside("열림", true, answers)) {
            var u = new Unlocks(db, new Outside.Line(lock.url)); String id = "AP-U1"; boolean never = first == null;
            if (first == Outside.Net.OK) { try (var app = new Child(Unlocks.class, db.name, lock.url)) { app.hear("꺼짐"); } }
            else { id = u.approve("U1", "B17"); lock.net = never ? Outside.Net.LOSE_COMMAND : first; u.send(u.job(id)); if (!never && first != Outside.Net.HOLD) lock.net = Outside.Net.OK; }
            if (first == Outside.Net.HOLD) u.beforeCancel = lock::arrive;                     // 세 번 안 닿은 줄 알았는데, 취소 직전에 닿아요
            u.untilSettled(id);
            say("%s: %s, 자전거 %s, 실제로 열린 횟수 %d", name, u.told(id), db.bike("B17"), lock.effects.size());
            must(u.job(id).state().equals(end) && lock.effects.size() == opened, name);
            if (never) { say("  그 뒤 늦은 명령이 닿으면: %s, 열린 횟수 %d", lock.run("C-U1", 8), lock.effects.size()); must(lock.effects.isEmpty(), "열리면 안 돼요"); }
        }
    }
}

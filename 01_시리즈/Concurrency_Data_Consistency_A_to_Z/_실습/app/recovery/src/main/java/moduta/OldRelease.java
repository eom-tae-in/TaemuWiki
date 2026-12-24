package moduta;

import static moduta.Db.*;

/** U1의 늦은 되돌리기가, 그사이 U2가 빌린 자전거를 풀어 버릴까요? 장치 앞의 옛 명령도 함께 봐요. */
class OldRelease {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (boolean careful : new boolean[]{false, true}) {
                db.run("schema.sql"); db.run("device.sql"); var u = new Unlocks(db, new Outside.Line("http://127.0.0.1:1")); String mine = u.approve("U1", "B17"); var old = u.job(mine);
                db.jdbc.sql("UPDATE unlock_job SET job_state = 'SENT' WHERE approval_id = 'AP-U1'").update();
                db.jdbc.sql("UPDATE bike SET bike_state = 'AVAILABLE', version_no = 9 WHERE tenant_id = 'A' AND bike_id = 'B17'").update();   // 직원이 먼저 풀어 줌
                u.approve("U2", "B17"); String before = db.bike("B17");
                int rows = careful ? u.release(u.job(mine), "늦은 되돌리기") : releaseBlind(db);
                say("%s: U2가 빌린 뒤 %s, U1의 늦은 되돌리기 %d행, 그 뒤 %s", careful ? "번호를 견주면" : "자전거 이름만 보면", before, rows, db.bike("B17")); must((rows == 0) == careful, "예상과 달라요");
            }
        });
        try (var lock = new Outside("열림", true, true)) {
            var line = new Outside.Line(lock.url); String b = line.send("C-U2", 10), a = line.send("C-U1", 8);
            System.out.printf("장치도 번호를 견주면: U2의 10번 %s, 늦게 온 U1의 8번 %s, 열린 횟수 %d%n", b, a, lock.effects.size()); must(lock.effects.size() == 1, "옛 명령은 안 돼요");
        }
    }
    // #region blind
    /** 틀린 예: 지금 누구의 대여인지 안 봐요. */
    static int releaseBlind(Db db) {
        return db.jdbc.sql("""
                UPDATE bike SET bike_state = 'AVAILABLE',
                                version_no = version_no + 1
                WHERE tenant_id = 'A' AND bike_id = 'B17'
                """).update();
    }
    // #endregion
}

package moduta;

import static moduta.Db.*;

/** 같은 앱을 세 프로세스로 띄우면 예약 작업은 몇 번 실행되고, 요금은 몇 번 붙을까요? */
class ThreePods {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            for (String mode : new String[]{"every", "claim"}) {
                db.run("fee.sql"); db.jdbc.sql("DROP TABLE IF EXISTS job_run").update();
                db.jdbc.sql("CREATE TABLE job_run (tick_no BIGINT PRIMARY KEY, pod_id BIGINT NOT NULL)").update();
                try (var a = new Child(Cron.class, db.name, mode); var b = new Child(Cron.class, db.name, mode); var c = new Child(Cron.class, db.name, mode)) {
                    a.hear("준비"); b.hear("준비"); c.hear("준비");
                    while (System.currentTimeMillis() % 2000 < 1000 || System.currentTimeMillis() % 2000 > 1300) Thread.sleep(20);     // 정시와 정시 사이에서 세기 시작
                    a.lines.clear(); b.lines.clear(); c.lines.clear();
                    Thread.sleep(6000);                                                                                             // 정시가 세 번 지나가요
                    int runs = a.heard("실행") + b.heard("실행") + c.heard("실행");
                    say("%s: 정시 3번에 실행 %d번, 원장 %s", mode.equals("every") ? "그냥 셋을 띄우면" : "차례마다 한 Pod만 맡으면", runs, new Charger(db).books("R1"));
                    must(runs == (mode.equals("every") ? 9 : 3) && new Charger(db).net("R1") == 800, "예상과 달라요");
                }
            }
        });
    }
}

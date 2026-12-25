package ch45;

import static ch45.Unlock.*;
import static kit.Kit.*;

import kit.Proc;

/** 대여 프로그램이 세 곳에서 죽어요. 다시 켠 프로그램이 "여는 중"을 찾아 이어 가요. */
public class DiesWhileOpening {
    /** 따로 켜지는 대여 프로그램. args: 대여, 자물쇠의 포트, 죽는 곳 */
    public static class Rider {
        public static void main(String[] a) throws Exception {
            var db = pg(); String id = a[0]; long until = System.currentTimeMillis() + 1000;
            hold(db, id); if (a[2].equals("hold")) Runtime.getRuntime().halt(9);
            write(db, "UPDATE s45.rental SET state = 'OPENING', until = ? WHERE id = ?", until, id); if (a[2].equals("written")) Runtime.getRuntime().halt(9);
            ask(Integer.parseInt(a[1]), "/open?rental=" + id + "&how=ok&until=" + until); Runtime.getRuntime().halt(9);
        }
    }
    //#region recover
    /** 켜질 때 한 번, 그 뒤로도 가끔 돌려요. */
    static void recover(java.sql.Connection db, int lock) throws Exception {
        long now = System.currentTimeMillis();
        write(db, "UPDATE s45.rental SET state = 'CANCELLED'"
                + " WHERE state = 'HELD'"               // 아직 부르지 않았어요
                + " AND held_at < now() - interval '1 second'");
        write(db, "UPDATE s45.rental SET state = 'UNSURE'"
                + " WHERE state = 'OPENING' AND until < ?", now);
        for (String id : rows(db, "SELECT id FROM s45.rental"
                + " WHERE state = 'UNSURE'")) settle(db, id, lock);
    }
    //#endregion
    public static void main(String[] args) throws Exception {
        int[] w = {32, 16, 14}; row(w, "죽은 때", "DB에 남은 것", "자물쇠", "다시 켠 뒤");
        try (var db = pg(); var lock = new Proc(LockServer.class)) {
            tables(db); var all = new String[][]{{"hold", "확보만 하고"}, {"written", "\"여는 중\"을 적고, 부르기 전에"}, {"opened", "열린 뒤, 답을 적기 전에"}}; var left = new String[3]; var real = new String[3];
            for (int i = 0; i < 3; i++) { Proc.lines(Rider.class, all[i][0], lock.port, all[i][0]); left[i] = ko(state(db, all[i][0])); real[i] = real(lock.port, all[i][0]); }
            nap(1500); recover(db, lock.port);
            for (int i = 0; i < 3; i++) row(w, all[i][1], left[i], real[i], ko(state(db, all[i][0])));
        }
    }
}

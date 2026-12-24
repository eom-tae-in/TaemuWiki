package ch46;

import bike.reward.*;
import lab.*;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.concurrent.*;

import static lab.Lab.*;

/** 새벽 정산을 서버 두 대가 함께 시작하고, 한 대는 절반쯤에서 죽어요. 반납 100건, 하나에 200점이니 20,000점이 맞아요. */
public class TwoSchedulers {
    enum Way { 그냥, 실행기록만, 맡기와원장 }
    // #region naive
    /** 원장도 맡기도 없이, 어제 반납을 읽어 잔액에 더해요. */
    static void naive(JdbcClient db, int dieAt) {
        int n = 0;
        for (String rider : db.sql("SELECT rider_id FROM ride WHERE tenant_id = 'A'")
                .query(String.class).list()) {
            if (n++ == dieAt) die();
            db.sql("INSERT INTO balance VALUES ('A', ?, 200) ON DUPLICATE KEY "
                    + "UPDATE points = points + 200").param(rider).update();
        }
    }
    /** 날짜를 적은 쪽만 실행해요. 적은 다음에 죽으면요? */
    static boolean onlyOnce(JdbcClient db) {
        return db.sql("""
                INSERT IGNORE INTO settle_run VALUES ('A', ?, 'me', NOW(3), NOW(3))
                """).param(Night.DAY).update() == 1;
    }
    // #endregion

    static void run(Way way, org.springframework.context.ApplicationContext app, String me, int dieAt) {
        var db = app.getBean(JdbcClient.class); var job = app.getBean(SettleJob.class); var ledger = app.getBean(RewardLedger.class);
        switch (way) {
            case 그냥 -> naive(db, dieAt);
            case 실행기록만 -> { if (onlyOnce(db)) naive(db, dieAt); }
            case 맡기와원장 -> {
                if (dieAt < 0) { job.run("A", Night.DAY, me); return; }
                check(job.claim("A", Night.DAY, me), "맡음");
                for (var r : ledger.unpaid("A", Night.DAY, Night.DAY.plusDays(1), dieAt)) ledger.pay(r);
                die();
            }
        }
    }
    /** 절반쯤에서 죽는 서버. 다른 프로세스예요. */
    public static class Dies { public static void main(String[] a) { run(Way.valueOf(a[1]), Night.service(1, Db.attach(a[0])), "s1", 50); } }

    public static void main(String[] args) throws Exception {
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Way way : Way.values()) {
                try (var db = Night.fresh("rd46s", 100, 10); var s1 = Night.service(1, db); var s2 = Night.service(1, db)) {
                    var gate = new CyclicBarrier(2);
                    var a = pool.submit(() -> { gate.await(); run(way, s1, "s1", -1); return 0; }); var b = pool.submit(() -> { gate.await(); run(way, s2, "s2", -1); return 0; }); a.get(); b.get();
                    say("%s 둘이 함께 시작:       %s", pad(name(way), 22), Night.sums(db));
                }
                try (var db = Night.fresh("rd46d", 100, 10); var s2 = Night.service(1, db)) {
                    ended(child(Dies.class, db.schema, way)); String half = Night.sums(db);
                    run(way, s2, "s2", -1); if (way == Way.맡기와원장) { check(half, Night.sums(db), "기한 전에는 못 맡아요"); pause(2100); run(way, s2, "s2", -1); }
                    say("%s 절반에서 죽고 다시:   %s", pad("", 22), Night.sums(db));
                }
            }
        }
    }
    static String name(Way w) { return switch (w) { case 그냥 -> "그냥 실행"; case 실행기록만 -> "실행 기록만"; case 맡기와원장 -> "맡기 + 지급 원장"; }; }
}

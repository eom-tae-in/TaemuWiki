package moduta;

import java.net.http.HttpTimeoutException;
import java.util.*;

/** 승인하고, 잠금을 열고, 모르면 확인하고, 안 되면 되돌려요. 상태는 모두 unlock_job 표에 있어요. */
class Unlocks {
    record Job(String approval, String command, String bike, int version, String state, int tries) { }
    static final int MAX_TRIES = 3;
    final Db db; final Outside.Line lock; Runnable beforeSend = () -> { }, beforeCancel = () -> { };
    Unlocks(Db db, Outside.Line lock) { this.db = db; this.lock = lock; }

    /** 자전거 확보, 승인, 보낼 명령을 한 트랜잭션에. */
    String approve(String rider, String bike) {
        return db.tx.execute(s -> {
            if (db.jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = ? AND bike_state = 'AVAILABLE'").param(bike).update() != 1) throw new IllegalStateException("BIKE_UNAVAILABLE");
            int version = db.jdbc.sql("SELECT version_no FROM bike WHERE tenant_id = 'A' AND bike_id = ?").param(bike).query(Integer.class).single(); String id = "AP-" + rider;
            db.jdbc.sql("INSERT INTO approval VALUES ('A', ?, ?, 'APPROVE', ?, ?, ?)").params(id, rider, "k-" + rider, bike, version).update();
            db.jdbc.sql("INSERT INTO unlock_job VALUES ('A', ?, ?, ?, ?, 'READY', 0, '아직 안 보냄', CURRENT_TIMESTAMP(6))").params(id, "C-" + rider, bike, version).update();
            return id;
        });
    }
    // #region send
    /** 보낸다고 먼저 적고 보내요. 그래야 READY는 "안 보낸 것이 확실함"이에요. */
    void send(Job j) throws Exception {
        if (!move(j, "READY", "SENT", "보냄, 답을 기다림")
                && !again(j)) return;                    // 다른 일꾼이 맡았어요
        beforeSend.run();                                                // 기록
        try {
            settle(j, lock.send(j.command(), j.version()));
        } catch (HttpTimeoutException e) {
            checkLater(j);                               // 실패가 아니라 "모름"
        }
    }
    // #endregion

    // #region check
    /** 답을 못 받은 명령을 확인해요. 정해진 시각마다 불려요. */
    void check(Job j) throws Exception {
        String seen = lock.find(j.command());
        if (seen.equals("CANNOT_TELL")) {
            move(j, "SENT", "ASK_HUMAN", "장치가 결과를 못 알려 줌");
        } else if (!seen.equals("NOT_SEEN")) {
            settle(j, seen);
        } else if (j.tries() < MAX_TRIES) {
            send(j);                                     // 같은 번호로 다시
        } else {
            beforeCancel.run();                                          // 기록
            settle(j, lock.cancel(j.command()));         // 늦게 와도 못 열게
        }
    }
    // #endregion

    // #region settle
    /** 장치가 한 말로만 끝을 정해요. */
    private void settle(Job j, String said) {
        switch (said) {
            case "DONE" -> move(j, "SENT", "OPENED", "장치가 열었다고 답함");
            case "CANCELLED" -> release(j, "장치가 안 열겠다고 답함");
            default -> move(j, "SENT", "ASK_HUMAN", "뜻밖의 답 " + said);
        }
    }
    // #endregion

    // #region release
    /** 우리가 확보했던 그 번호일 때만 자전거를 풀어요. */
    int release(Job j, String why) {
        return db.tx.execute(s -> {
            if (!move(j, "SENT", "RELEASED", why)) return 0;
            return db.jdbc.sql("""
                    UPDATE bike SET bike_state = 'AVAILABLE',
                                    version_no = version_no + 1
                    WHERE tenant_id = 'A' AND bike_id = ?
                      AND bike_state = 'HELD' AND version_no = ?
                    """).params(j.bike(), j.version()).update();
        });
    }
    // #endregion

    // #region move
    /** 내가 본 상태에서만 옮겨요. 0행이면 다른 일꾼이 먼저 옮긴 거예요. */
    private boolean move(Job j, String from, String to, String evidence) {
        return db.jdbc.sql("""
                UPDATE unlock_job SET job_state = ?, evidence = ?,
                    tries = tries + CASE WHEN ? = 'SENT' THEN 1 ELSE 0 END
                WHERE tenant_id = 'A' AND approval_id = ? AND job_state = ?
                """).params(to, evidence, to, j.approval(), from).update() == 1;
    }
    // #endregion
    private void checkLater(Job j) { db.jdbc.sql("UPDATE unlock_job SET next_check_at = CURRENT_TIMESTAMP(6) + INTERVAL '5' SECOND WHERE tenant_id = 'A' AND approval_id = ?").param(j.approval()).update(); }
    private boolean again(Job j) { return db.jdbc.sql("UPDATE unlock_job SET tries = tries + 1, evidence = '다시 보냄' WHERE tenant_id = 'A' AND approval_id = ? AND job_state = 'SENT' AND tries = ?").params(j.approval(), j.tries()).update() == 1; }
    Job job(String approval) { return db.jdbc.sql("SELECT approval_id, command_id, bike_id, held_version, job_state, tries FROM unlock_job WHERE approval_id = ?").param(approval).query((r, i) -> new Job(r.getString(1), r.getString(2), r.getString(3), r.getInt(4), r.getString(5), r.getInt(6))).single(); }
    /** 끝날 때까지 점검을 되풀이해요. 실제로는 next_check_at마다 한 번씩이에요. */
    void untilSettled(String approval) throws Exception { for (int i = 0; i < 10; i++) { var j = job(approval); if (j.state().equals("READY")) send(j); else if (j.state().equals("SENT")) check(j); else return; } throw new IllegalStateException("끝나지 않음"); }
    String told(String approval) { return db.jdbc.sql("SELECT job_state, evidence, tries FROM unlock_job WHERE approval_id = ?").param(approval).query((r, i) -> r.getString(1) + "(" + r.getString(2) + ", 보낸 횟수 " + r.getInt(3) + ")").single(); }

    /** args: DB, 장치 주소. 승인하고 보내기 직전에 꺼져요. */
    public static void main(String[] args) throws Exception {
        var u = new Unlocks(new Db(args[0]), new Outside.Line(args[1])); String id = u.approve("U1", "B17");
        System.out.println("꺼짐 승인 뒤"); System.out.flush(); Runtime.getRuntime().halt(1);
    }
}

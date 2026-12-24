package ch26;

import static lab.Lab.*;

import java.util.*;
import lab.*;

/** 앞 번호를 받은 트랜잭션이 늦게 커밋해요. "마지막으로 본 번호 뒤"만 찾는 릴레이는 그 편지를 영영 못 봐요. */
public class LateCommit {
    public static void main(String[] args) throws Exception {
        try (var pg = new Pg("late", "returns"); var slow = pg.open()) {
            slow.setAutoCommit(false);
            Returns.put(slow, "t", "E1", "A:R1", "느린 반납");                       // 번호 1을 받았지만 아직 커밋 전
            pg.tx(db -> { Returns.put(db, "t", "E2", "A:R2", "빠른 반납"); return null; });   // 번호 2, 먼저 커밋
            long last = 0; var byNumber = new ArrayList<String>(); var byMark = new ArrayList<String>();
            for (int round = 1; round <= 2; round++) {
                // #region two
                var after = pg.rows("SELECT seq, event_id FROM outbox WHERE seq > ? ORDER BY seq", last);
                var unsent = pg.rows("SELECT seq, event_id FROM outbox WHERE sent_at IS NULL ORDER BY seq");
                // #endregion
                for (String r : after) { byNumber.add(r); last = Long.parseLong(r.split(" ")[0]); }
                for (String r : unsent) { byMark.add(r); pg.run("UPDATE outbox SET sent_at = now() WHERE event_id = ?", r.split(" ")[1]); }
                say("%d번째 바퀴 → 마지막 번호 뒤 %s, 안 보낸 것 %s", round, after, unsent);
                if (round == 1) { slow.commit(); say("  느린 반납이 이제 커밋했어요(번호 1)"); }
            }
            say("찾은 편지 → 마지막 번호로 %d통, 표시로 %d통", byNumber.size(), byMark.size());
        }
    }
}

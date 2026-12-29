package ch29;

import static lab.Lab.*;

import java.util.*;

/** 번호를 받은 차례와 커밋된 차례는 달라요. "마지막으로 본 번호"만 기억하는 중계기는 무엇을 놓치나요? */
public class LateCommit {
    static final String ADD = "INSERT INTO letters(ride) VALUES (?) RETURNING seq";
    public static void main(String[] a) throws Exception {
        try (var slow = open(); var fast = open(); var relay = open()) {
            script(relay, "DROP TABLE IF EXISTS letters; CREATE TABLE letters(seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, ride text, sent boolean NOT NULL DEFAULT false)");
            // #region gap
            slow.setAutoCommit(false);
            long first = one(slow, ADD, "R1");           // 번호 1을 받고 아직 커밋 전
            long second = one(fast, ADD, "R2");          // 번호 2를 받고 바로 커밋
            // #endregion
            long last = 0; var cursor = new ArrayList<String>(); var marks = new ArrayList<String>();
            for (int round = 1; round <= 2; round++) {
                for (var r : rows(relay, "SELECT seq, ride FROM letters WHERE seq > ? ORDER BY seq", last)) { last = Long.parseLong(r.split(" ")[0]); cursor.add(r.substring(r.length() - 2)); }
                for (var r : rows(relay, "SELECT ride FROM letters WHERE NOT sent ORDER BY seq")) { marks.add(r); write(relay, "UPDATE letters SET sent = true WHERE ride = ?", r); }
                if (round == 1) slow.commit();           // 번호 1이 이제야 보여요
            }
            say("R1은 번호 %d, R2는 번호 %d. R2가 먼저 커밋됐어요", first, second);
            say("마지막 번호 뒤만 보기    보낸 것 %s", cursor); say("안 보낸 것을 모두 보기   보낸 것 %s", marks);
        }
    }
}

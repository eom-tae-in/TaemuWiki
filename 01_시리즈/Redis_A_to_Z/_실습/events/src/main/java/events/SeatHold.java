package events;

import lab.Db;

import static lab.Lab.*;

/** 연습문제 25: 영화 좌석을 10분 잡아 두기. 만료 소식이 끝내 안 와도 다음 사람이 잡을 수 있나요? */
public class SeatHold {
    // #region hold
    static final String HOLD = """
            UPDATE seat SET holder = ?, held_until = NOW(3) + INTERVAL 10 MINUTE
            WHERE seat_no = 'C7' AND paid = 0
              AND (holder IS NULL OR held_until <= NOW(3))
            """;
    static final String PAY = """
            UPDATE seat SET paid = 1
            WHERE seat_no = 'C7' AND holder = ? AND held_until > NOW(3)
            """;
    // #endregion
    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd25s", 2)) {
            db.run("CREATE TABLE seat (seat_no VARCHAR(4) PRIMARY KEY, holder VARCHAR(8), held_until DATETIME(3), paid INT NOT NULL DEFAULT 0);\nINSERT INTO seat (seat_no) VALUES ('C7')");
            say("U1이 잡기: %d행, 바로 U2가 잡기: %d행", db.update(HOLD, "U1"), db.update(HOLD, "U2"));
            db.update("UPDATE seat SET held_until = NOW(3) - INTERVAL 1 SECOND");       // 10분이 지났고, 만료 소식은 안 왔어요
            say("10분 뒤, 소식 없이");
            say("U1이 늦게 결제: %d행", db.update(PAY, "U1"));
            say("U2가 잡기: %d행, U2가 결제: %d행", db.update(HOLD, "U2"), db.update(PAY, "U2"));
        }
    }
}

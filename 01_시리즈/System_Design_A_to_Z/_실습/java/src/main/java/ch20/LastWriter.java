package ch20;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.Random;

/** 서버 두 대가 같은 자전거의 상태를 차례로 고쳐요. 뒤에 고친 것이 남아야 해요. 서버 2의 시계는 150ms 느려요. */
public class LastWriter {
    // #region wall
    static void newerTimeWins(Connection c, String state, long myClock)
            throws Exception {
        write(c, """
            UPDATE bike_state SET state = ?, at = ?
             WHERE id = 1 AND at < ?""", state, myClock, myClock);
    }
    // #endregion
    // #region version
    static void nextVersionOnly(Connection c, String state, long iSaw)
            throws Exception {
        write(c, """
            UPDATE bike_state SET state = ?, version = version + 1
             WHERE id = 1 AND version = ?""", state, iSaw);
    }
    // #endregion
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, "DROP TABLE IF EXISTS bike_state; CREATE TABLE bike_state(id int PRIMARY KEY, state text, at bigint, version bigint)");
            var random = new Random(20); int lostByTime = 0, lostByVersion = 0;
            for (int i = 0; i < 1000; i++) {
                script(c, "DELETE FROM bike_state; INSERT INTO bike_state VALUES (1, '가능', 0, 7)");
                long now = 1_000_000L + i * 1000L, gap = random.nextInt(300);       // 서버 2가 서버 1의 결과를 보고 0~300ms 뒤에 고쳐요
                newerTimeWins(c, "이용 중", now); newerTimeWins(c, "고장", now + gap - 150);
                if (!one(c, "SELECT state FROM bike_state").equals("고장")) lostByTime++;
                script(c, "DELETE FROM bike_state; INSERT INTO bike_state VALUES (1, '가능', 0, 7)");
                nextVersionOnly(c, "이용 중", 7); nextVersionOnly(c, "고장", 8);
                if (!one(c, "SELECT state FROM bike_state").equals("고장")) lostByVersion++;
            }
            say("나중에 적은 '고장'이 사라진 횟수 (1,000번 가운데)"); say("  큰 시각이 이기게   %4d번", lostByTime); say("  본 버전 다음만 받기 %4d번", lostByVersion);
        }
    }
}

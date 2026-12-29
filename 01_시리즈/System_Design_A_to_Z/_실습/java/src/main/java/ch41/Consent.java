package ch41;

import static lab.Lab.*;
import java.util.*;

/** 저녁 8시에 이벤트 알림 1,000건을 만들어 두고 다음 날 아침까지 보내요. 그 사이 이용자들이 알림을 꺼요. */
public class Consent {
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            say("언제 확인하나           보냄    끈 사람에게 감   대여 알림까지 막힘");
            for (int way = 0; way < 3; way++) {
                script(c, "DROP TABLE IF EXISTS wish, box; CREATE TABLE wish (user_id int, kind text, wants boolean NOT NULL, PRIMARY KEY (user_id, kind)); CREATE TABLE box (id serial PRIMARY KEY, user_id int, kind text, state text NOT NULL DEFAULT 'READY');"
                    + "INSERT INTO wish SELECT u, k, NOT (k = 'EVENT' AND u % 10 = 0) FROM generate_series(1, 1000) u, unnest(ARRAY['EVENT','RENTAL']) k");
                script(c, "INSERT INTO box (user_id, kind) SELECT user_id, kind FROM wish WHERE wants");                    // 만들 때 한 번 확인
                script(c, "UPDATE wish SET wants = false WHERE kind = 'EVENT' AND user_id % 20 = 5");                        // 밤사이 50명이 껐어요
                // #region send
                String check = switch (way) {
                    case 0 -> "true";                                             // 만들 때 봤으니 그냥 보냄
                    case 1 -> "NOT EXISTS (SELECT 1 FROM wish w"                  // 하나라도 껐으면 막음
                        + " WHERE w.user_id = box.user_id AND NOT w.wants)";
                    default -> "EXISTS (SELECT 1 FROM wish w WHERE w.user_id = box.user_id"
                        + " AND w.kind = box.kind AND w.wants)";                    // 보낼 때, 그 종류만
                };
                write(c, "UPDATE box SET state = CASE WHEN " + check
                    + " THEN 'SENT' ELSE 'SKIPPED' END WHERE state = 'READY'");
                // #endregion
                say("%s%,5d건 %10d건 %14d건", pad(List.of("만들 때만", "보낼 때, 한 칸으로", "보낼 때, 종류별로").get(way), 22), (long) one(c, "SELECT count(*) FROM box WHERE state = 'SENT'"),
                    (long) one(c, "SELECT count(*) FROM box JOIN wish USING (user_id, kind) WHERE state = 'SENT' AND NOT wants"), (long) one(c, "SELECT count(*) FROM box JOIN wish USING (user_id, kind) WHERE state = 'SKIPPED' AND kind = 'RENTAL'"));
            }
        }
    }
}

package ch29;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.*;

/** 반납 1,000건. 50번째마다 두 번의 저장 사이에서 앱이 꺼져요. 브로커는 다른 DB 연결의 표로 흉내 내요. */
public class DualWrite {
    static class Died extends RuntimeException {}
    static void maybeDie(int ride) { if (ride % 50 == 0) throw new Died(); }
    interface Way { void go(Connection db, Connection broker, int ride) throws Exception; }

    // #region ways
    static void dbFirst(Connection db, Connection broker, int ride) throws Exception {
        write(db, "INSERT INTO returned VALUES (?)", ride);
        maybeDie(ride);                                          // 여기서 꺼지면 아무도 몰라요
        write(broker, "INSERT INTO topic(ride) VALUES (?)", ride);
    }
    static void eventFirst(Connection db, Connection broker, int ride)
            throws Exception {
        write(broker, "INSERT INTO topic(ride) VALUES (?)", ride);
        maybeDie(ride);                                          // 없는 반납이 이미 알려졌어요
        write(db, "INSERT INTO returned VALUES (?)", ride);
    }
    static void outbox(Connection db, Connection broker, int ride) throws Exception {
        db.setAutoCommit(false);
        try {
            write(db, "INSERT INTO returned VALUES (?)", ride);
            maybeDie(ride);                                      // 둘 다 없던 일이 돼요
            write(db, "INSERT INTO letters(ride) VALUES (?)", ride);
            db.commit();
        } finally { db.rollback(); db.setAutoCommit(true); }
    }
    // #endregion
    static void relay(Connection db, Connection broker) throws Exception {
        for (var r : rows(db, "SELECT ride FROM letters WHERE NOT sent ORDER BY ride")) { write(broker, "INSERT INTO topic(ride) VALUES (?)", Integer.parseInt(r)); write(db, "UPDATE letters SET sent = true WHERE ride = ?", Integer.parseInt(r)); }
    }
    static void run(String name, Way way) throws Exception {
        try (var db = open(); var broker = open()) {
            script(db, "DROP TABLE IF EXISTS returned, topic, letters; CREATE TABLE returned(ride int PRIMARY KEY); CREATE TABLE topic(pos serial, ride int); CREATE TABLE letters(ride int PRIMARY KEY, sent boolean DEFAULT false)");
            for (int i = 1; i <= 1000; i++) try { way.go(db, broker, i); } catch (Died e) { /* 앱이 다시 켜져 다음 요청을 받아요 */ }
            relay(db, broker);
            say("%-22s 반납 %,5d건, 사건 %,5d건, 알려지지 않은 반납 %2s건, 없는 반납의 사건 %2s건", name, (long) one(db, "SELECT count(*) FROM returned"), (long) one(db, "SELECT count(*) FROM topic"),
                one(db, "SELECT count(*) FROM returned r WHERE NOT EXISTS (SELECT FROM topic t WHERE t.ride = r.ride)"), one(db, "SELECT count(*) FROM topic t WHERE NOT EXISTS (SELECT FROM returned r WHERE t.ride = r.ride)"));
        }
    }
    public static void main(String[] a) throws Exception { run("DB 먼저, 사건 나중", DualWrite::dbFirst); run("사건 먼저, DB 나중", DualWrite::eventFirst); run("사건도 같은 DB에", DualWrite::outbox); }
}

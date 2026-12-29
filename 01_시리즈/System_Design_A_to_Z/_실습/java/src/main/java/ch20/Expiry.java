package ch20;

import static lab.Lab.*;

import java.sql.Connection;
import java.time.*;

/** 확보한 지 2분이 지난 자전거를 풀어 줘요. 서버의 시계가 40초 빠르면 무슨 일이 생기나요? */
public class Expiry {
    // #region app
    /** 만료를 서버의 시계로 판단해요. */
    static int byServerClock(Connection c, Clock clock) throws Exception {
        return write(c, """
            UPDATE hold_until SET released = true
             WHERE NOT released AND expires_at < ?""", OffsetDateTime.now(clock));
    }
    // #endregion
    // #region db
    /** 적을 때도, 견줄 때도 DB의 시계 하나로만 해요. */
    static int byDbClock(Connection c) throws Exception {
        return write(c, """
            UPDATE hold_until SET released = true
             WHERE NOT released AND expires_at < now()""");
    }
    // #endregion
    static void run(String title, Clock clock) throws Exception {
        try (var c = open()) {
            // 0~179초 전에 확보한 180건. 기한은 확보한 때부터 120초
            script(c, "TRUNCATE hold_until; INSERT INTO hold_until SELECT g, now() - g * interval '1 second' + interval '120.5 seconds', false FROM generate_series(0, 179) g");
            int released = clock == null ? byDbClock(c) : byServerClock(c, clock);
            long early = one(c, "SELECT count(*) FROM hold_until WHERE released AND expires_at > now()");
            say("%-22s 풀어 준 것 %3d건, 그 가운데 아직 기한이 남은 것 %d건", title, released, early);
        }
    }
    public static void main(String[] a) throws Exception {
        try (var c = open()) { script(c, "DROP TABLE IF EXISTS hold_until; CREATE TABLE hold_until(id int, expires_at timestamptz, released boolean)"); }
        run("맞는 서버 시계", Clock.systemUTC()); run("40초 빠른 서버 시계", Clock.offset(Clock.systemUTC(), Duration.ofSeconds(40))); run("DB 시계", null);
        try (var c = open()) {
            c.setAutoCommit(false); String t1 = one(c, "SELECT now()::time(1)::text || ' / ' || clock_timestamp()::time(1)::text"); Thread.sleep(1500);
            String t2 = one(c, "SELECT now()::time(1)::text || ' / ' || clock_timestamp()::time(1)::text"); var x = t1.split(" / "); var y = t2.split(" / ");
            say("%n한 트랜잭션에서 1.5초 뒤: now()는 %s, clock_timestamp()는 %s", x[0].equals(y[0]) ? "그대로" : "바뀜", x[1].equals(y[1]) ? "그대로" : "흘러감");
        }
    }
}

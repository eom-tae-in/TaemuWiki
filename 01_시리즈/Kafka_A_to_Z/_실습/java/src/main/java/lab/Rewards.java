package lab;

import static lab.Pg.*;

import java.sql.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;

/** 여러 서버가 함께 돌려도 되는 보상 지급. 수신 기록, 지급 원장, 충돌, 잔액을 DB 트랜잭션 하나에 적어요. */
public final class Rewards {
    private Rewards() {}
    public static final String CONSUMER = "rewards";

    /** 반납 사건 한 건과, 그것이 있던 자리 */
    public record Event(String tenant, String ride, String user, String id, int points, String cluster, String topic, int partition, long offset) {
        /** "A:R1 | E1,200" 모양을 읽어요. 손님은 늘 U1이에요. */
        public static Event of(ConsumerRecord<String, String> r) {
            String[] k = r.key().split(":"), v = r.value().split(",");
            return new Event(k[0], k[1], "U1", v[0], Integer.parseInt(v[1]), "lab", r.topic(), r.partition(), r.offset());
        }
        public static Event of(String tenant, String ride, String id, int points, long offset) { return new Event(tenant, ride, "U1", id, points, "lab", "t", 0, offset); }
        /** 업무 값만 정해진 순서로 이어요. 필드 순서나 추적 번호가 달라도 같은 글자가 돼요. */
        public String content() { return tenant + "|" + ride + "|RETURN|" + user + "|" + points; }
    }

    public static String apply(Pg pg, Event e) throws Exception { return pg.tx(db -> apply(db, e)); }

    // #region sql
    static final String
        NEW_RECEIPT = "INSERT INTO inbox VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING",
        FIRST_RECEIPT = """
            SELECT content FROM inbox
            WHERE tenant_id = ? AND consumer = ? AND event_id = ?""",
        NEW_PAYOUT = """
            INSERT INTO payout VALUES (?, ?, 'RETURN', ?, ?, ?)
            ON CONFLICT DO NOTHING""",
        FIRST_PAYOUT = """
            SELECT user_id, points FROM payout
            WHERE tenant_id = ? AND ride_id = ? AND reward_rule = 'RETURN'""",
        ADD_BALANCE = """
            INSERT INTO balance VALUES (?, ?, ?) ON CONFLICT (tenant_id, user_id)
            DO UPDATE SET points = balance.points + EXCLUDED.points""";
    // #endregion

    // #region apply
    public static String apply(Connection db, Event e) throws SQLException {
        // 1. 같은 사건인가? 다른 서버가 처리 중이면 그쪽이 끝날 때까지 여기서 기다려요
        if (run(db, NEW_RECEIPT, e.tenant(), CONSUMER, e.id(), e.content()) == 0) {
            String first = rows(db, FIRST_RECEIPT,
                    e.tenant(), CONSUMER, e.id()).get(0);
            return first.equals(e.content()) ? "REPLAY"
                    : keep(db, e, "같은 사건 ID, 다른 내용");
        }
        // 2. 같은 지급인가?
        if (run(db, NEW_PAYOUT,
                e.tenant(), e.ride(), e.user(), e.points(), e.id()) == 0) {
            String first = rows(db, FIRST_PAYOUT, e.tenant(), e.ride()).get(0);
            return first.equals(e.user() + " " + e.points()) ? "SAME_GRANT"
                    : keep(db, e, "같은 지급, 다른 값");
        }
        // 3. 새로 지급했을 때만 잔액을 더해요
        run(db, ADD_BALANCE, e.tenant(), e.user(), e.points());
        return "APPLIED";
    }
    // #endregion

    // #region keep
    /** 버리지도, 지급하지도 않고 원래 있던 자리와 함께 보관해요. 다시 읽어도 한 줄이에요. */
    static String keep(Connection db, Event e, String why) throws SQLException {
        run(db, "INSERT INTO conflict VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING",
                e.cluster(), e.topic(), e.partition(), e.offset(), CONSUMER, e.id(), why, e.content());
        return "CONFLICT";
    }
    // #endregion
}

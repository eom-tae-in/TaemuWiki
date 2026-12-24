package message;

import org.springframework.jdbc.core.simple.JdbcClient;

/** U1의 지갑과 기록을 처음으로 되돌리고 읽어요. 1,000점, 버전 7에서 시작해요. */
public class Wallet {
    public static void seed(JdbcClient jdbc) {
        for (String t : new String[]{"event_conflict", "reward_grant", "inbox", "wallet", "outbox", "ride_return", "wallet_change"}) jdbc.sql("DELETE FROM " + t).update();
        jdbc.sql("INSERT INTO wallet VALUES ('A','U1',1000,7)").update();
    }
    public static int points(JdbcClient jdbc) { return count(jdbc, "SELECT points FROM wallet WHERE tenant_id = 'A' AND rider_id = 'U1'"); }
    public static int rows(JdbcClient jdbc, String table) { return count(jdbc, "SELECT COUNT(*) FROM " + table); }
    static int count(JdbcClient jdbc, String sql) { return jdbc.sql(sql).query(Integer.class).single(); }
}

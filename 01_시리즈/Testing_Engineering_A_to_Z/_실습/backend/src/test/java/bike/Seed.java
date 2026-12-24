package bike;

import org.springframework.jdbc.core.simple.JdbcClient;

/** 처음 상태로 되돌려요. 자전거 세 대, 승인 없음. */
public class Seed {
    public static void reset(JdbcClient jdbc) {
        for (String table : new String[]{"attempt_log", "approval", "bike"}) jdbc.sql("DELETE FROM " + table).update();
        jdbc.sql("INSERT INTO bike VALUES ('A','B17','AVAILABLE',7), ('A','B18','AVAILABLE',7), ('B','B17','AVAILABLE',7)").update();
    }
    public static String bike(JdbcClient jdbc, String tenant, String number) {
        return jdbc.sql("SELECT CONCAT(bike_state, ' ', version_no) FROM bike WHERE tenant_id = ? AND bike_id = ?").params(tenant, number).query(String.class).single();
    }
    public static int approvals(JdbcClient jdbc) { return jdbc.sql("SELECT COUNT(*) FROM approval").query(Integer.class).single(); }

    /** U1의 지갑은 1,000점, 버전 7이에요. 받은 이벤트는 없어요. */
    public static void wallet(JdbcClient jdbc) {
        for (String table : new String[]{"event_conflict", "reward_grant", "inbox", "wallet"}) jdbc.sql("DELETE FROM " + table).update();
        jdbc.sql("INSERT INTO wallet VALUES ('A','U1',1000,7)").update();
    }
    public static int points(JdbcClient jdbc) { return jdbc.sql("SELECT points FROM wallet WHERE tenant_id = 'A' AND rider_id = 'U1'").query(Integer.class).single(); }
}

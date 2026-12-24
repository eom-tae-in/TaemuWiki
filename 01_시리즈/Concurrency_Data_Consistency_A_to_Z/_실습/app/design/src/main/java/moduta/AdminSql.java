package moduta;

import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;

/** 승인이 쓰기 직전에, 우리 코드를 지나지 않는 관리용 SQL이 같은 자전거를 막아 둬요. 어느 설계가 알아챌까요? */
class AdminSql {
    // #region admin
    static final String FORGOT = """
            UPDATE bike SET bike_state = 'HELD'
            WHERE tenant_id = 'A' AND bike_id = 'B17'
            """;                                       // 번호를 안 올렸어요
    static final String RIGHT = """
            UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
            WHERE tenant_id = 'A' AND bike_id = 'B17'
            """;
    // #endregion

    public static void main(String[] args) throws Exception {
        for (var db : Service.DBS.entrySet()) {
            System.out.println("[" + db.getValue() + "] 고장 신고로 B17을 막는 SQL이 끼어들면");
            for (var d : Design.NAMES.entrySet()) try (var s = new Design(db.getKey(), d.getKey(), 1)) {
                String forgot = run(s, FORGOT), right = run(s, RIGHT);
                System.out.printf("  %s | 번호를 안 올리는 SQL: %s | 번호도 올리는 SQL: %s%n", d.getValue(), forgot, right);
                boolean over = forgot.contains("막은 것을 덮어씀"); if (over != Set.of("local-lock", "version").contains(d.getKey())) throw new AssertionError(d + forgot);
            }
        }
    }
    static String run(Design s, String sql) throws Exception {
        s.reset(); var admin = new String[]{""};
        BeforeUpdate.then = BeforeUpdate.once(() -> admin[0] = block(s, sql));
        var answer = s.post("A", "U1", "k1", "B17"); BeforeUpdate.then = () -> { };
        String end = answer.status() == 201 ? (admin[0].equals("막음") ? "승인, 막은 것을 덮어씀" : "승인, 관리 SQL은 기다리다 포기") : "거절 " + answer.code();
        if (s.approvals() != (answer.status() == 201 ? 1 : 0)) throw new AssertionError("승인 " + s.approvals());
        return end + ", " + s.bike("A", "B17");
    }
    static String block(Design s, String sql) {
        boolean mysql = s.db.equals("mysql"); String host = System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost");
        try (var c = DriverManager.getConnection(mysql ? "jdbc:mysql://" + host + ":33307/moduta?useSSL=false&allowPublicKeyRetrieval=true" : "jdbc:postgresql://" + host + ":35433/moduta", mysql ? "root" : "moduta", mysql ? "root" : "moduta"); var q = c.createStatement()) {
            q.execute(mysql ? "SET innodb_lock_wait_timeout = 1" : "SET lock_timeout = '1s'");
            return q.executeUpdate(sql) == 1 ? "막음" : "0행";
        } catch (SQLException e) { return "기다리다 포기"; }
    }
}

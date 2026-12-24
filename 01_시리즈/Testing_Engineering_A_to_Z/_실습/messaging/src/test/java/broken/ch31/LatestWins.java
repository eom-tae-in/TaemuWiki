package broken.ch31;

import org.springframework.jdbc.core.simple.JdbcClient;

/** 결함: 증분인데도 번호가 큰 것만 받아요. 늦게 온 앞 번호를 버려요. */
public class LatestWins {
    private final JdbcClient jdbc;
    public LatestWins(JdbcClient jdbc) { this.jdbc = jdbc; }
    // #region wrong
    public void receive(String rider, int version, int delta) {
        jdbc.sql("""
                UPDATE wallet SET points = points + ?, version_no = ?
                WHERE tenant_id = 'A' AND rider_id = ? AND version_no < ?""")
                .params(delta, version, rider, version).update();
    }
    // #endregion
}

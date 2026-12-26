package ch26;

import static kit.Kit.*;

import java.sql.Connection;

/** PostgreSQL의 행 단위 보안. SQL에서 지역을 빼먹어도 DB가 붙여 줘요. 진짜 PostgreSQL이 필요해요. */
public class RowRules {
    // #region setup
    static final String[] RULE = {
        "CREATE TABLE rental (tenant text, rental_id text, bike text, "
            + "PRIMARY KEY (tenant, rental_id))",
        "INSERT INTO rental VALUES "
            + "('A','R1','B17'), ('A','R2','B28'), ('B','R1','B93')",
        "ALTER TABLE rental ENABLE ROW LEVEL SECURITY",
        "CREATE POLICY by_tenant ON rental "
            + "USING (tenant = current_setting('app.tenant', true)) "
            + "WITH CHECK (tenant = current_setting('app.tenant', true))",
        "CREATE ROLE ride_app LOGIN",
        "GRANT SELECT, INSERT, UPDATE ON rental TO ride_app",
    };
    // #endregion

    static String all(Connection c) { return attempt(() -> { var r = rows(c, "SELECT tenant || ':' || bike FROM rental ORDER BY 1"); return r.isEmpty() ? "0줄" : String.join(", ", r); }); }

    public static void main(String[] args) {
        int[] w = {48, 30};
        try (var owner = pg()) {
            sql(owner, "DROP SCHEMA public CASCADE", "CREATE SCHEMA public", "GRANT USAGE ON SCHEMA public TO public", "DROP ROLE IF EXISTS ride_app"); sql(owner, RULE);
            String url = System.getenv("PG_URL").replace("user=postgres", "user=ride_app");
            try (var app = open(url)) {
                row(w, "SELECT … FROM rental (지역 조건 없음)", "보인 줄");
                row(w, "지역을 안 알려 줌", all(app));
                // #region use
                app.setAutoCommit(false);
                write2(app, "SELECT set_config('app.tenant', ?, true)", "B");
                row(w, "이 거래의 지역은 B", all(app));
                app.commit();                    // true라서 거래와 함께 끝나요
                row(w, "거래가 끝난 뒤 같은 연결", all(app));
                // #endregion
                app.commit(); write2(app, "SELECT set_config('app.tenant', ?, true)", "B");
                row(w, "B인데 A의 줄을 넣으려 함", attempt(() -> write(app, "INSERT INTO rental VALUES ('A','R9','B00')")).replace("실패: new row violates row-level security policy for table \"rental\"", "거절(행 규칙)")); app.rollback();
                app.setAutoCommit(true); say(""); row(w, "연결을 돌려쓰는데 지역을 연결에 붙여 두면", "다음 요청이 본 줄");
                write2(app, "SELECT set_config('app.tenant', ?, false)", "A"); row(w, "앞 요청은 A, 다음 요청이 지역을 깜빡함", all(app));
            }
            row(w, "표 주인(postgres)으로 접속한 프로그램", all(owner));
        } catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
    }
    static void write2(Connection c, String sql, String v) { one(c, sql, v); }
}

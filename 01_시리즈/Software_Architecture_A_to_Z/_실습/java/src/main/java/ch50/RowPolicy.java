package ch50;

import static kit.Kit.*;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;

/** PostgreSQL의 행 수준 보안. H06이에요. 기준 코드는 고치지 않고 따로 만든 표에서 해요. */
public class RowPolicy {
    static void tables(Connection admin) {
        sql(admin, "DROP SCHEMA IF EXISTS s50 CASCADE", "DROP ROLE IF EXISTS s50_app", "DROP ROLE IF EXISTS s50_owner", "CREATE ROLE s50_owner LOGIN", "CREATE ROLE s50_app LOGIN", "CREATE SCHEMA s50 AUTHORIZATION s50_owner", "GRANT USAGE ON SCHEMA s50 TO s50_app", "SET ROLE s50_owner", "CREATE TABLE s50.rental(tenant text, id text, rider text, PRIMARY KEY(tenant, id))", "INSERT INTO s50.rental VALUES('A','R1','U1'),('B','R1','U1')", "GRANT SELECT, INSERT, UPDATE ON s50.rental TO s50_app");
        //#region policy
        sql(admin, "ALTER TABLE s50.rental ENABLE ROW LEVEL SECURITY", """
                CREATE POLICY same_region ON s50.rental
                USING (tenant = current_setting('app.region', true))""");
        //#endregion
        sql(admin, "RESET ROLE");
    }
    static String url(String role) { return System.getenv("PG_URL").replace("user=postgres", "user=" + role); }
    static String seen(Connection c) { return attempt(() -> rows(c, "SELECT tenant FROM s50.rental WHERE id = 'R1' ORDER BY 1")).replace("[]", "안 보임"); }
    static final int[] W = {46, 18};

    public static void main(String[] args) throws Exception {
        try (var admin = pg()) {
            tables(admin); row(W, "누가, 어떻게", "R1을 찾으면"); 
            try (var app = open(url("s50_app")); var owner = open(url("s50_owner"))) {
                row(W, "앱 계정, 지역을 안 알려 줌", seen(app)); sql(app, "SET app.region = 'A'"); row(W, "앱 계정, 지역 A", seen(app));
                row(W, "앱 계정, 지역 A에서 B의 대여를 넣음", put(app));
                row(W, "표의 주인", seen(owner)); sql(owner, "ALTER TABLE s50.rental FORCE ROW LEVEL SECURITY"); row(W, "표의 주인, FORCE를 켠 뒤", seen(owner)); row(W, "최고 관리자(postgres), FORCE를 켠 뒤", seen(admin));
            }
            say("\n[연결을 돌려쓸 때] 풀에 연결은 하나예요");
            try (var pool = new HikariDataSource()) {
                pool.setJdbcUrl(url("s50_app")); pool.setMaximumPoolSize(1);
                try (var a = pool.getConnection()) { sql(a, "SET app.region = 'A'"); } try (var next = pool.getConnection()) { row(W, "SET으로 A를 정하고 돌려준 뒤, 다음 사람", seen(next)); sql(next, "RESET app.region"); }
                //#region local
                try (var a = pool.getConnection()) {
                    a.setAutoCommit(false);
                    one(a, "SELECT set_config('app.region', ?, true)", "A"); // 이 거래만
                    row(W, "거래 안에서만 A로 정함", seen(a));
                    a.commit();
                }
                //#endregion
                try (var next = pool.getConnection()) { row(W, "  다음 사람", seen(next)); }
            }
            sql(admin, "DROP SCHEMA s50 CASCADE", "DROP ROLE s50_app", "DROP ROLE s50_owner");
        }
    }
    static String put(Connection c) { try { write(c, "INSERT INTO s50.rental VALUES('B','R9','U1')"); return "들어감"; } catch (Sql e) { return "거절 " + e.state; } }
}

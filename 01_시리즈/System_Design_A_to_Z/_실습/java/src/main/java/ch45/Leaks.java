package ch45;

import static lab.Lab.*;
import java.sql.Connection;

/** 지역 조건을 빠뜨린 SQL을 DB가 막아 주게 하고, 그 보호가 언제 안 듣는지 봐요. A는 1,000건, B는 300건이에요. */
public class Leaks {
    static final String COUNT = "SELECT count(*) FROM l_rides WHERE state = 'ACTIVE'";     // 지역 조건을 빠뜨렸어요
    static Connection as(String user) throws Exception { return java.sql.DriverManager.getConnection(pgUrl().replace("user=postgres", "user=" + user)); }

    public static void main(String[] a) throws Exception {
        try (var root = open()) {
            script(root, """
                DROP TABLE IF EXISTS l_rides; DROP ROLE IF EXISTS l_owner; DROP ROLE IF EXISTS l_app;
                CREATE ROLE l_owner LOGIN; CREATE ROLE l_app LOGIN; GRANT CREATE, USAGE ON SCHEMA public TO l_owner;
                CREATE TABLE l_rides (id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, tenant_id text NOT NULL, state text NOT NULL, phone text UNIQUE);
                INSERT INTO l_rides(tenant_id, state, phone) SELECT CASE WHEN n <= 1000 THEN 'A' ELSE 'B' END, 'ACTIVE', 'P' || n FROM generate_series(1, 1300) n;
                CREATE INDEX ON l_rides (tenant_id, state); ALTER TABLE l_rides OWNER TO l_owner; GRANT SELECT, INSERT, UPDATE ON l_rides TO l_app""");
            try (var app = as("l_app")) { say("[조건을 빠뜨린 SQL]  B의 화면에 보인 수: %s", (Object) one(app, COUNT)); }
            // #region policy
            script(root, """
                ALTER TABLE l_rides ENABLE ROW LEVEL SECURITY;
                CREATE POLICY own_region ON l_rides
                  USING (tenant_id = current_setting('app.tenant', true))""");
            // #endregion
            say("[행 수준 보안을 켠 뒤, 같은 SQL]");
            try (var app = as("l_app")) {
                say("  지역을 안 알려 준 연결: %s", (Object) one(app, COUNT));
                one(app, "SELECT set_config('app.tenant', 'B', false)"); say("  B라고 알려 준 연결:     %s", (Object) one(app, COUNT));
                try { write(app, "INSERT INTO l_rides(tenant_id, state) VALUES ('A', 'ACTIVE')"); } catch (java.sql.SQLException e) { say("  B가 A의 줄을 넣으면:    거절(%s)", e.getSQLState()); }
                try { write(app, "INSERT INTO l_rides(tenant_id, state, phone) VALUES ('B', 'ACTIVE', 'P7')"); } catch (java.sql.SQLException e) { say("  A만 쓰는 전화번호를 넣으면: 이미 있다고 알려 줘요(%s)", e.getSQLState()); }
            }
            try (var owner = as("l_owner")) {
                say("  표의 주인으로 들어오면: %s", (Object) one(owner, COUNT));
                script(root, "ALTER TABLE l_rides FORCE ROW LEVEL SECURITY"); say("  주인에게도 강제하면:    %s", (Object) one(owner, COUNT));
            }
            say("  관리자로 들어오면:      %s", (Object) one(root, COUNT));
        }
        try (var pool = new com.zaxxer.hikari.HikariDataSource()) {
            pool.setJdbcUrl(pgUrl().replace("user=postgres", "user=l_app")); pool.setMaximumPoolSize(1);
            say("[연결 하나를 두 요청이 이어서 쓰면]");
            // #region session
            try (var c = pool.getConnection()) {              // A의 요청
                one(c, "SELECT set_config('app.tenant', 'A', false)");     // 연결에 남아요
            }
            try (var c = pool.getConnection()) {              // B의 요청. 설정을 깜빡했어요
                say("  연결에 남긴 설정:   B의 요청이 본 수 %s", (Object) one(c, COUNT));
                script(c, "RESET app.tenant");
            }
            // #endregion
            // #region local
            try (var c = pool.getConnection()) {              // A의 요청
                c.setAutoCommit(false);
                one(c, "SELECT set_config('app.tenant', 'A', true)");      // 이 트랜잭션까지만
                say("  트랜잭션 설정:      A의 요청이 본 수 %s", (Object) one(c, COUNT));
                c.commit(); c.setAutoCommit(true);
            }
            try (var c = pool.getConnection()) {              // B의 요청. 또 깜빡했어요
                say("                      B의 요청이 본 수 %s", (Object) one(c, COUNT));
            }
            // #endregion
        }
        try (var app = as("l_app")) {
            one(app, "SELECT set_config('app.tenant', 'B', false)");
            say("[보호가 색인을 쓰는가]  %s", plan(app, COUNT).uses("Index Cond: ((tenant_id = current_setting('app.tenant'::text, true))") ? "tenant_id 색인을 써요" : "표를 다 훑어요");
        }
    }
}

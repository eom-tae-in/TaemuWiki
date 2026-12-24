package moduta;

import static moduta.Db.*;

import java.sql.*;

/** 2단계 커밋: MySQL과 PostgreSQL이 모두 "커밋할 수 있어요"라고 답한 뒤, 결정할 쪽이 꺼졌어요. */
class TwoPhase {
    static Connection open(String name) throws SQLException {
        String host = System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost"); boolean my = name.equals("mysql");
        return DriverManager.getConnection(my ? "jdbc:mysql://" + host + ":33307/moduta?useSSL=false&allowPublicKeyRetrieval=true" : "jdbc:postgresql://" + host + ":35433/moduta", my ? "root" : "moduta", my ? "root" : "moduta");
    }
    static void run(Connection c, String... all) throws SQLException { for (String s : all) try (var st = c.createStatement()) { st.execute(s); } }
    static String busy(String name) throws SQLException {
        try (var c = open(name)) {
            run(c, name.equals("mysql") ? "SET SESSION innodb_lock_wait_timeout = 1" : "SET lock_timeout = '1s'");
            try { run(c, HOLD.replace("HELD", "AVAILABLE")); return "바꿈"; } catch (SQLException e) { return "1초 기다리다 포기"; }
        }
    }
    static final String HOLD = "UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = 'B17'";
    public static void main(String[] args) throws Exception {
        var my = new Db("mysql"); var pg = new Db("postgres"); my.run("schema.sql"); pg.run("schema.sql");
        // #region prepare
        try (var a = open("mysql"); var b = open("postgres")) {
            run(a, "XA START 'ride-1'", HOLD, "XA END 'ride-1'",
                    "XA PREPARE 'ride-1'");              // "커밋할 수 있어요"
            run(b, "BEGIN", HOLD, "PREPARE TRANSACTION 'ride-1'");
        }                                                // 결정하기 전에 꺼짐
        // #endregion
        System.out.printf("둘 다 준비한 뒤 결정하는 쪽이 꺼짐: MySQL %s, PostgreSQL %s%n", my.bike("B17"), pg.bike("B17"));
        System.out.printf("  다른 손님이 B17을 바꾸려 하면: MySQL %s, PostgreSQL %s%n", busy("mysql"), busy("postgres"));
        // #region recover
        int inMy = count("mysql", "XA RECOVER");         // 결정을 기다리는 것
        int inPg = count("postgres", "SELECT gid FROM pg_prepared_xacts");
        // #endregion
        System.out.printf("  결정을 기다리는 트랜잭션: MySQL %d개, PostgreSQL %d개%n", inMy, inPg); must(inMy == 1 && inPg == 1, "둘 다 남아야 해요");
        try (var a = open("mysql"); var b = open("postgres")) { run(a, "XA COMMIT 'ride-1'"); run(b, "COMMIT PREPARED 'ride-1'"); }
        System.out.printf("돌아와서 기록대로 커밋하면: MySQL %s, PostgreSQL %s%n", my.bike("B17"), pg.bike("B17")); must(my.bike("B17").equals("HELD·8") && pg.bike("B17").equals("HELD·8"), "둘 다");
    }
    static int count(String name, String sql) throws SQLException { try (var c = open(name); var st = c.createStatement(); var r = st.executeQuery(sql)) { int n = 0; while (r.next()) n++; return n; } }
}

import java.sql.*;

public class RoleProbe {
    static String url;

    static void expectNumber(Connection c, String query, int expected) throws SQLException {
        try (var s = c.createStatement(); var rs = s.executeQuery(query)) {
            if (!rs.next() || rs.getInt(1) != expected) throw new AssertionError(query);
        }
    }

    static void denied(Connection c, String query, String label) throws SQLException {
        try (var s = c.createStatement()) {
            s.execute(query);
            throw new AssertionError("unexpected permission: " + label);
        } catch (SQLException error) {
            if (!"42501".equals(error.getSQLState())) throw error;
            System.out.println(label + " SQLSTATE=42501");
        }
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(args[0]);
        url = "jdbc:postgresql://127.0.0.1:" + port + "/postgres?connectTimeout=5";
        var rp = System.getenv("LAB09_RENT");
        var wp = System.getenv("LAB09_POINTS");
        if (!rp.matches("[0-9a-f]{48}") || !wp.matches("[0-9a-f]{48}"))
            throw new IllegalStateException("use the temporary launcher");
        try (var admin = DriverManager.getConnection(url, "lab09", System.getenv("LAB09_PW"));
             var s = admin.createStatement()) {
            s.execute("CREATE ROLE rent_app LOGIN PASSWORD '" + rp + "'");
            s.execute("CREATE ROLE points_app LOGIN PASSWORD '" + wp + "'");
            if (args.length == 2 && args[1].equals("--suite")) {
                s.execute("CREATE DATABASE lab_rental OWNER rent_app");
                s.execute("CREATE DATABASE lab_reward OWNER points_app");
                s.execute("REVOKE CONNECT ON DATABASE lab_rental, lab_reward FROM PUBLIC");
                s.execute("GRANT CONNECT ON DATABASE lab_rental TO rent_app");
                s.execute("GRANT CONNECT ON DATABASE lab_reward TO points_app");
            }
            s.execute("CREATE SCHEMA rides");
            s.execute("CREATE SCHEMA benefits");
            s.execute("REVOKE ALL ON SCHEMA rides, benefits FROM PUBLIC");
            s.execute("GRANT USAGE ON SCHEMA rides, benefits TO rent_app, points_app");
            s.execute("CREATE TABLE rides.rental(tenant text, rid text, PRIMARY KEY(tenant,rid))");
            s.execute("CREATE TABLE benefits.credit(tenant text, rid text, points int NOT NULL,"
                      + " PRIMARY KEY(tenant,rid))");
            s.execute("GRANT SELECT, INSERT ON rides.rental TO rent_app");
            s.execute("GRANT SELECT, INSERT ON benefits.credit TO points_app");
        }

        try (var rent = DriverManager.getConnection(url, "rent_app", rp);
             var points = DriverManager.getConnection(url, "points_app", wp);
             var a = rent.createStatement(); var b = points.createStatement()) {
            a.executeUpdate("INSERT INTO rides.rental VALUES ('A','R1'),('B','R1')");
            b.executeUpdate("INSERT INTO benefits.credit VALUES ('A','R1',200)");
            expectNumber(rent, "SELECT count(*) FROM rides.rental WHERE rid='R1'", 2);
            expectNumber(rent, "SELECT count(*) FROM rides.rental WHERE tenant='A' AND rid='R1'", 1);
            expectNumber(points, "SELECT sum(points) FROM benefits.credit", 200);
            System.out.println("same local id: unscoped=2 scoped=1, credit=200");
            denied(rent, "SELECT * FROM benefits.credit", "rent reads credit");
            denied(points, "SELECT * FROM rides.rental", "points reads rental");
            denied(rent, "INSERT INTO benefits.credit VALUES ('B','R1',999)", "rent writes credit");
            expectNumber(points, "SELECT count(*) FROM benefits.credit", 1);
            System.out.println("final credit rows=1");
        }
    }
}
